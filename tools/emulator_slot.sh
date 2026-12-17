#!/usr/bin/env bash
# Two emulator slots shared by parallel agents (see AGENTS.md section 4).
#
#   source tools/emulator_slot.sh acquire <owner-name>
#       Waits for a free slot (slot 1, then slot 2, 20 s between rounds, gives up after
#       90 minutes with status 1), writes the owner file, exports ANDROID_SERIAL, EMU_SLOT and
#       ADB, boots that slot's emulator if adb does not list its serial, and waits for
#       sys.boot_completed.
#   bash tools/emulator_slot.sh release     (or: source tools/emulator_slot.sh release)
#       Removes the lock dir of $EMU_SLOT.
#
# `acquire` must be sourced so the exports reach your shell. The script never changes shell
# options (no set -e / set -u) and never calls exit when sourced, so it is safe to source from
# a `set -e` shell: a normal wait or a failed probe does not end the caller. Every failure
# is reported as a non-zero return status instead.
#
# Overridable for tests: EMU_LOCK_BASE (default /c/dev), EMU_POLL_SECONDS (20),
# EMU_GIVE_UP_SECONDS (5400), EMU_BOOT_TIMEOUT_SECONDS (600), EMU_AVD (Pixel_8_API_36),
# EMU_SKIP_BOOT=1 (take the lock and export variables only).

_emu_lock_dir() {  # $1 = slot number
    case "$1" in
        1) printf '%s\n' "${EMU_LOCK_BASE:-/c/dev}/.emulator-lock" ;;
        2) printf '%s\n' "${EMU_LOCK_BASE:-/c/dev}/.emulator-lock-2" ;;
        *) return 1 ;;
    esac
}

_emu_serial() {  # $1 = slot number
    case "$1" in
        1) printf '%s\n' "emulator-5554" ;;
        2) printf '%s\n' "emulator-5556" ;;
        *) return 1 ;;
    esac
}

# Slot 2 needs its own AVD: one writable AVD cannot run twice, and -read-only is refused while
# slot 1 runs writable. avdmanager is not installed here, so the AVD "<avd>_b" is created by
# copying the AVD's config.ini (no absolute paths in it); the emulator builds the data
# partition on first boot (slow first start, about 3 minutes).
_emu_ensure_avd_b() {  # $1 = base AVD name
    local home="${ANDROID_AVD_HOME:-$HOME/.android/avd}" base="$1" copy="$1_b"
    [ -f "$home/$copy.ini" ] && return 0
    if [ ! -f "$home/$base.avd/config.ini" ]; then
        echo "emulator_slot: AVD $base not found in $home" >&2
        return 1
    fi
    mkdir -p "$home/$copy.avd" || return 1
    sed -e "s/^AvdId=.*/AvdId=$copy/" -e "s/^avd.ini.displayname=.*/avd.ini.displayname=${base//_/ } B/" \
        "$home/$base.avd/config.ini" > "$home/$copy.avd/config.ini" || return 1
    printf 'avd.ini.encoding=UTF-8\npath=%s\npath.rel=avd/%s.avd\ntarget=%s\n' \
        "$(cygpath -w "$home/$copy.avd" 2>/dev/null || echo "$home/$copy.avd")" "$copy" \
        "$(sed -n 's/^target=//p' "$home/$base.ini")" > "$home/$copy.ini"
}

# Starts the emulator of slot $1 in the background.
_emu_start() {
    local slot="$1" sdk="$2" port avd log
    port="$(_emu_serial "$slot")" || return 1
    port="${port#emulator-}"
    avd="${EMU_AVD:-Pixel_8_API_36}"
    log="${EMU_LOCK_BASE:-/c/dev}/.emulator-slot-$slot.log"
    if [ "$slot" = 2 ]; then
        _emu_ensure_avd_b "$avd" || return 1
        avd="${avd}_b"
    fi
    nohup "$sdk/emulator/emulator" -avd "$avd" -port "$port" \
        -no-snapshot-save -no-boot-anim -no-window -gpu swiftshader_indirect \
        > "$log" 2>&1 < /dev/null &
    disown 2>/dev/null || true
    return 0
}

# Waits until serial $2 is listed by adb and reports sys.boot_completed=1.
_emu_wait_boot() {
    local adb="$1" serial="$2" limit="${EMU_BOOT_TIMEOUT_SECONDS:-600}" waited=0
    while [ "$waited" -lt "$limit" ]; do
        if [ "$("$adb" -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then
            return 0
        fi
        sleep 2
        waited=$((waited + 2))
    done
    echo "emulator_slot: $serial did not finish booting within ${limit}s" >&2
    return 1
}

_emu_acquire() {
    local owner="${1:-}" slot lock waited=0 poll give_up sdk serial
    if [ -z "$owner" ]; then
        echo "usage: source tools/emulator_slot.sh acquire <owner-name>" >&2
        return 2
    fi
    poll="${EMU_POLL_SECONDS:-20}"
    give_up="${EMU_GIVE_UP_SECONDS:-5400}"
    sdk="${LOCALAPPDATA:+$LOCALAPPDATA/Android/Sdk}"
    sdk="${ANDROID_SDK_ROOT:-${sdk:-$HOME/AppData/Local/Android/Sdk}}"

    slot=""
    while [ -z "$slot" ]; do
        for n in 1 2; do
            lock="$(_emu_lock_dir "$n")"
            if mkdir "$lock" 2>/dev/null; then
                slot="$n"
                break
            fi
        done
        if [ -z "$slot" ]; then
            if [ "$waited" -ge "$give_up" ]; then
                echo "emulator_slot: no free slot after ${give_up}s, giving up" >&2
                return 1
            fi
            sleep "$poll"
            waited=$((waited + poll))
        fi
    done

    serial="$(_emu_serial "$slot")"
    printf '%s %s\n' "$owner" "$(date)" > "$lock/owner"
    export EMU_SLOT="$slot" ANDROID_SERIAL="$serial" ADB="$sdk/platform-tools/adb"
    echo "emulator_slot: acquired slot $slot ($serial) for $owner after ${waited}s"

    if [ "${EMU_SKIP_BOOT:-0}" = 1 ]; then
        return 0
    fi
    if ! "$ADB" devices | grep -q "^$serial[[:space:]]"; then
        _emu_start "$slot" "$sdk" || { _emu_release; return 1; }
    fi
    if ! _emu_wait_boot "$ADB" "$serial"; then
        echo "emulator_slot: lock for slot $slot is still held; run 'release' when done" >&2
        return 1
    fi
    return 0
}

_emu_release() {
    local lock
    if [ -z "${EMU_SLOT:-}" ]; then
        echo "emulator_slot: EMU_SLOT is not set, nothing to release" >&2
        return 1
    fi
    lock="$(_emu_lock_dir "$EMU_SLOT")" || { echo "emulator_slot: bad EMU_SLOT '$EMU_SLOT'" >&2; return 1; }
    rm -rf "$lock"
    echo "emulator_slot: released slot $EMU_SLOT"
    unset EMU_SLOT
    return 0
}

_emu_main() {
    case "${1:-}" in
        acquire) _emu_acquire "${2:-}" ;;
        release) _emu_release ;;
        *) echo "usage: source tools/emulator_slot.sh acquire <owner-name> | tools/emulator_slot.sh release" >&2; return 2 ;;
    esac
}

if [ "${BASH_SOURCE[0]}" = "$0" ] && [ "${1:-}" = acquire ]; then
    echo "emulator_slot: acquire must be sourced: source tools/emulator_slot.sh acquire <owner-name>" >&2
    exit 2
fi
_emu_main "$@"
_emu_status=$?
unset -f _emu_main
if [ "${BASH_SOURCE[0]}" = "$0" ]; then
    exit "$_emu_status"   # executed (not sourced): safe to exit
fi
_emu_rc=$_emu_status
unset _emu_status
return "$_emu_rc" 2>/dev/null
