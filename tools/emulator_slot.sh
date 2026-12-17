#!/usr/bin/env bash
# Emulator slots shared by parallel agents (see AGENTS.md section 4).
#
#   bash tools/emulator_slot.sh acquire <owner>     (or: source tools/emulator_slot.sh acquire <owner>)
#       Takes the first free slot (slot 1, 2, ... up to $EMU_SLOTS, default 3), polling every
#       20 s and giving up after 90 minutes. Writes "<owner> <date>" to the lock's owner file,
#       boots the slot's emulator if adb does not list its serial, waits until
#       sys.boot_completed is 1 and `pm path android` reports a package (so the first connected
#       run cannot start before PackageManager is up), and prints
#       SLOT=<k> SERIAL=<serial>  as the LAST line of stdout (progress goes to
#       stderr). When sourced it also exports EMU_SLOT, ANDROID_SERIAL and ADB.
#       A second acquire by the same owner returns the slot that owner already holds.
#       If anything fails after the lock was taken, the lock is released again.
#   bash tools/emulator_slot.sh release <slot> <owner>
#       Removes the lock of <slot> only when its owner file names <owner>. The emulator keeps
#       running (booting costs minutes).
#
# Status: 0 ok, 1 usage or other error, 3 no free slot before the give-up time, 4 emulator did
# not boot (the lock is released). The script never changes shell options and never calls exit
# when sourced; all failures are return codes, so under `set -e` write
#   source tools/emulator_slot.sh acquire me || { echo "no slot"; exit 1; }
#
# Slot k: lock dir /c/dev/.emulator-lock (k=1) or /c/dev/.emulator-lock-k, port 5552+2k,
# serial emulator-<port>, AVD Pixel_8_API_36 (k=1) or Pixel_8_API_36_<letter> (b, c, ...).
#
# Overridable (tests): EMU_LOCK_BASE (/c/dev), EMU_SLOTS (3), EMU_POLL_SECONDS (20),
# EMU_GIVE_UP_SECONDS (5400), EMU_BOOT_TIMEOUT_SECONDS (600), EMU_AVD (Pixel_8_API_36),
# EMU_SKIP_BOOT=1 (take the lock only, never touch adb or the emulator).

_emu_lock_dir() {  # $1 = slot
    if [ "$1" = 1 ]; then
        printf '%s\n' "${EMU_LOCK_BASE:-/c/dev}/.emulator-lock"
    else
        printf '%s\n' "${EMU_LOCK_BASE:-/c/dev}/.emulator-lock-$1"
    fi
}

_emu_port() { printf '%s\n' $((5552 + 2 * $1)); }

_emu_owner_of() {  # $1 = lock dir; prints the first word of its owner file
    local line=""
    [ -f "$1/owner" ] && read -r line < "$1/owner"
    printf '%s\n' "${line%% *}"
}

# Slot 1 uses the AVD itself; slot k>1 uses "<avd>_<letter>" (b for 2, c for 3, ...), a copy of
# the base AVD's config.ini. One writable AVD cannot run twice, and avdmanager is not installed.
# The copy is made once and never refreshed: after changing the base AVD, delete
# ~/.android/avd/<avd>_<letter>.* so it is recreated. First boot of a new AVD takes ~3 minutes.
_emu_avd_for() {  # $1 = slot
    local avd="${EMU_AVD:-Pixel_8_API_36}" letter
    if [ "$1" = 1 ]; then
        printf '%s\n' "$avd"
    else
        letter="$(printf "\\$(printf '%03o' $((96 + $1)))")"
        printf '%s\n' "${avd}_${letter}"
    fi
}

_emu_ensure_avd() {  # $1 = base AVD, $2 = copy name
    local home="${ANDROID_AVD_HOME:-$HOME/.android/avd}" base="$1" copy="$2" winpath
    [ -f "$home/$copy.ini" ] && return 0
    if [ ! -f "$home/$base.avd/config.ini" ]; then
        echo "emulator_slot: AVD $base not found in $home" >&2
        return 1
    fi
    mkdir -p "$home/$copy.avd" || return 1
    sed -e "s/^AvdId=.*/AvdId=$copy/" -e "s/^avd.ini.displayname=.*/avd.ini.displayname=$copy/" \
        "$home/$base.avd/config.ini" > "$home/$copy.avd/config.ini" || return 1
    winpath="$(cygpath -w "$home/$copy.avd" 2>/dev/null || printf '%s' "$home/$copy.avd")"
    printf 'avd.ini.encoding=UTF-8\npath=%s\npath.rel=avd/%s.avd\ntarget=%s\n' \
        "$winpath" "$copy" "$(sed -n 's/^target=//p' "$home/$base.ini")" > "$home/$copy.ini"
}

_emu_start() {  # $1 = slot, $2 = sdk dir
    local avd log
    avd="$(_emu_avd_for "$1")"
    if [ "$1" != 1 ]; then
        _emu_ensure_avd "${EMU_AVD:-Pixel_8_API_36}" "$avd" || return 1
    fi
    log="${EMU_LOCK_BASE:-/c/dev}/.emulator-slot-$1.log"
    nohup "$2/emulator/emulator" -avd "$avd" -port "$(_emu_port "$1")" \
        -no-snapshot-save -no-boot-anim -no-window -gpu swiftshader_indirect \
        > "$log" 2>&1 < /dev/null &
    disown 2>/dev/null || true
}

_emu_wait_boot() {  # $1 = adb, $2 = serial
    local waited=0 limit="${EMU_BOOT_TIMEOUT_SECONDS:-600}"
    while [ "$waited" -lt "$limit" ]; do
        if [ "$("$1" -s "$2" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] \
            && "$1" -s "$2" shell pm path android 2>/dev/null | tr -d '\r' | grep -q '^package:'; then
            return 0
        fi
        sleep 2
        waited=$((waited + 2))
    done
    echo "emulator_slot: $2 did not finish booting within ${limit}s" >&2
    return 1
}

# Boots the emulator of slot $1 if needed. Needs $adb and $sdk from the caller.
_emu_ensure_booted() {  # $1 = slot, $2 = adb, $3 = sdk
    local serial="emulator-$(_emu_port "$1")"
    if ! "$2" devices | grep -q "^$serial[[:space:]]"; then
        _emu_start "$1" "$3" || return 1
    fi
    _emu_wait_boot "$2" "$serial"
}

_emu_acquire() {
    local owner="${1:-}" slots="${EMU_SLOTS:-3}" poll="${EMU_POLL_SECONDS:-20}"
    local give_up="${EMU_GIVE_UP_SECONDS:-5400}" waited=0 n lock slot="" sdk adb serial
    case "$owner" in
        ""|*[[:space:]]*) echo "usage: emulator_slot.sh acquire <owner> (no spaces)" >&2; return 1 ;;
    esac
    case "$slots" in
        [1-9]) ;;
        *) echo "emulator_slot: EMU_SLOTS must be 1 to 9" >&2; return 1 ;;
    esac
    sdk="${LOCALAPPDATA:+$LOCALAPPDATA/Android/Sdk}"
    sdk="${ANDROID_SDK_ROOT:-${sdk:-$HOME/AppData/Local/Android/Sdk}}"
    adb="$sdk/platform-tools/adb"

    while [ -z "$slot" ]; do
        for ((n = 1; n <= slots; n++)); do   # an owner that already holds a slot gets it back
            if [ "$(_emu_owner_of "$(_emu_lock_dir "$n")")" = "$owner" ]; then
                slot="$n"
                echo "emulator_slot: $owner already holds slot $n" >&2
                break
            fi
        done
        if [ -z "$slot" ]; then
            for ((n = 1; n <= slots; n++)); do
                lock="$(_emu_lock_dir "$n")"
                if mkdir "$lock" 2>/dev/null; then
                    printf '%s %s\n' "$owner" "$(date)" > "$lock/owner"
                    slot="$n"
                    break
                fi
            done
        fi
        if [ -z "$slot" ]; then
            if [ "$waited" -ge "$give_up" ]; then
                echo "emulator_slot: no free slot after ${give_up}s, giving up" >&2
                return 3
            fi
            if [ $((waited % 60)) -eq 0 ]; then
                for ((n = 1; n <= slots; n++)); do
                    echo "emulator_slot: slot $n busy: $(cat "$(_emu_lock_dir "$n")/owner" 2>/dev/null)" >&2
                done
            fi
            sleep "$poll"
            waited=$((waited + poll))
        fi
    done

    serial="emulator-$(_emu_port "$slot")"
    echo "emulator_slot: $owner holds slot $slot ($serial) after ${waited}s" >&2
    if [ "${EMU_SKIP_BOOT:-0}" != 1 ] && ! _emu_ensure_booted "$slot" "$adb" "$sdk"; then
        _emu_release "$slot" "$owner" >&2
        return 4
    fi
    export EMU_SLOT="$slot" ANDROID_SERIAL="$serial" ADB="$adb"
    printf 'SLOT=%s SERIAL=%s\n' "$slot" "$serial"
}

_emu_release() {  # $1 = slot, $2 = owner
    local lock
    case "${1:-}" in
        [1-9]) ;;
        *) echo "usage: emulator_slot.sh release <slot> <owner>" >&2; return 1 ;;
    esac
    if [ -z "${2:-}" ]; then
        echo "usage: emulator_slot.sh release <slot> <owner>" >&2
        return 1
    fi
    lock="$(_emu_lock_dir "$1")"
    if [ "$(_emu_owner_of "$lock")" != "$2" ]; then
        echo "emulator_slot: slot $1 is not held by $2, leaving it alone" >&2
        return 1
    fi
    rm -rf "$lock"
    echo "emulator_slot: released slot $1"
    if [ "${EMU_SLOT:-}" = "$1" ]; then
        unset EMU_SLOT
    fi
}

_emu_main() {
    case "${1:-}" in
        acquire) _emu_acquire "${2:-}" ;;
        release) _emu_release "${2:-}" "${3:-}" ;;
        *) echo "usage: emulator_slot.sh acquire <owner> | release <slot> <owner>" >&2; return 1 ;;
    esac
}

_emu_main "$@"
_emu_rc=$?
unset -f _emu_main _emu_acquire _emu_release _emu_ensure_booted _emu_wait_boot _emu_start \
    _emu_ensure_avd _emu_avd_for _emu_owner_of _emu_port _emu_lock_dir
if [ "${BASH_SOURCE[0]}" = "$0" ]; then
    exit "$_emu_rc"
fi
eval "unset _emu_rc; return $_emu_rc"
