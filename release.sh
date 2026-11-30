#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

PACKAGE="com.xiaomi.moneymanager"
ACTIVITY="com.xiaomi.moneymanager/.MainActivity"
APK_PATH="app/build/outputs/apk/release/app-release.apk"

SKIP_TESTS=false
SKIP_BUILD=false
BUILD_ONLY=false
SERIAL=""
PAIR_ADDR=""
PAIR_CODE=""

usage() {
    cat <<'EOF'
Usage: ./release.sh [OPTIONS]

Build, test, install (preserving app data), launch, and verify Money Manager.

Options:
  -s, --serial <serial|ip:port>  Target device serial or Wireless Debugging IP:PORT
      --pair <ip:port> <code>    Pair Wireless Debugging first via `adb pair`
      --skip-tests               Run `assembleRelease` without `testReleaseUnitTest`
      --skip-build               Skip Gradle and install the existing APK
      --build-only               Build/test APK and exit without connecting to ADB
  -h, --help                     Show this help message

Examples:
  ./release.sh                                  # Test, build, auto-detect USB/Wi-Fi phone, install & launch
  ./release.sh -s 192.168.0.149:44747           # Connect directly to Wireless Debugging IP:PORT & release
  ./release.sh --pair 192.168.0.149:33629 123456
  ./release.sh --skip-build -s 192.168.0.149:44747
  ./release.sh --build-only                     # Only build & test app-release.apk
EOF
}

log() {
    printf '\n==> %s\n' "$*"
}

die() {
    printf '\nERROR: %s\n' "$*" >&2
    exit 1
}

while [[ $# -gt 0 ]]; do
    case "$1" in
        -s|--serial)
            [[ $# -ge 2 ]] || die "Missing value for $1"
            SERIAL="$2"
            shift 2
            ;;
        --pair)
            [[ $# -ge 3 ]] || die "Usage: --pair <ip:port> <code>"
            PAIR_ADDR="$2"
            PAIR_CODE="$3"
            shift 3
            ;;
        --skip-tests)
            SKIP_TESTS=true
            shift
            ;;
        --skip-build)
            SKIP_BUILD=true
            shift
            ;;
        --build-only)
            BUILD_ONLY=true
            shift
            ;;
        -h|--help)
            usage
            exit 0
            ;;
        *)
            die "Unknown option: $1 (run ./release.sh --help for usage)"
            ;;
    esac
done

if [[ "$SKIP_BUILD" == true && "$BUILD_ONLY" == true ]]; then
    die "--skip-build and --build-only cannot be used together"
fi

# 1. Build & unit tests
if [[ "$SKIP_BUILD" == false ]]; then
    GRADLE_TASKS=()
    if [[ "$SKIP_TESTS" == false ]]; then
        GRADLE_TASKS+=("testReleaseUnitTest")
    fi
    GRADLE_TASKS+=("assembleRelease")

    log "Running ./gradlew ${GRADLE_TASKS[*]}"
    ./gradlew "${GRADLE_TASKS[@]}" --console=plain
fi

[[ -f "$APK_PATH" ]] || die "APK not found at $SCRIPT_DIR/$APK_PATH"
APK_SIZE="$(du -h "$APK_PATH" | cut -f1)"
log "APK ready: $SCRIPT_DIR/$APK_PATH ($APK_SIZE)"

if [[ "$BUILD_ONLY" == true ]]; then
    exit 0
fi

# 2. ADB discovery & connection (prefer USB or direct IP:PORT over mDNS aliases)
command -v adb >/dev/null 2>&1 || die "'adb' not found in PATH"

if [[ -n "$PAIR_ADDR" ]]; then
    log "Pairing with $PAIR_ADDR"
    adb pair "$PAIR_ADDR" "$PAIR_CODE"
fi

is_ip_port() {
    [[ "$1" =~ ^[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+:[0-9]+$ ]]
}

list_attached_serials() {
    adb devices | awk -F'\t' 'NR > 1 && $2 == "device" { print $1 }'
}

TARGET=""

if [[ -n "$SERIAL" ]]; then
    if is_ip_port "$SERIAL"; then
        if ! list_attached_serials | grep -Fxq "$SERIAL"; then
            log "Connecting to $SERIAL"
            adb connect "$SERIAL"
        fi
        list_attached_serials | grep -Fxq "$SERIAL" || die "Device $SERIAL failed to reach 'device' state"
    fi
    TARGET="$SERIAL"
else
    ATTACHED="$(list_attached_serials || true)"

    # Priority 1: USB device
    USB_SERIAL="$(printf '%s\n' "$ATTACHED" | awk '!/:/ && !/_adb-tls-connect\._tcp$/ && NF { print; exit }')"
    if [[ -n "$USB_SERIAL" ]]; then
        TARGET="$USB_SERIAL"
    fi

    # Priority 2: Direct wireless IP:PORT device
    if [[ -z "$TARGET" ]]; then
        WIFI_IP_SERIAL="$(printf '%s\n' "$ATTACHED" | awk '/^[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+:[0-9]+$/ { print; exit }')"
        if [[ -n "$WIFI_IP_SERIAL" ]]; then
            TARGET="$WIFI_IP_SERIAL"
        fi
    fi

    # Priority 3: Discover _adb-tls-connect._tcp via mDNS and connect via direct IP:PORT
    if [[ -z "$TARGET" ]]; then
        MDNS_IP_PORT="$(adb mdns services 2>/dev/null | awk -F'\t' '$2 == "_adb-tls-connect._tcp" { print $3; exit }' || true)"
        if [[ -n "$MDNS_IP_PORT" ]] && is_ip_port "$MDNS_IP_PORT"; then
            log "Discovered wireless ADB endpoint $MDNS_IP_PORT via mDNS; connecting directly"
            if adb connect "$MDNS_IP_PORT"; then
                if list_attached_serials | grep -Fxq "$MDNS_IP_PORT"; then
                    TARGET="$MDNS_IP_PORT"
                fi
            fi
        fi
    fi

    # Priority 4: Fallback to any attached _adb-tls-connect._tcp alias
    if [[ -z "$TARGET" ]]; then
        MDNS_ALIAS="$(printf '%s\n' "$ATTACHED" | awk '/_adb-tls-connect\._tcp$/ { print; exit }')"
        if [[ -n "$MDNS_ALIAS" ]]; then
            TARGET="$MDNS_ALIAS"
        fi
    fi
fi

if [[ -z "$TARGET" ]]; then
    cat >&2 <<'EOF'

ERROR: No connected ADB device found.
Try one of:
  1. Connect your phone via USB with USB debugging enabled and run: ./release.sh
  2. Enable Developer options -> Wireless debugging and run:
       ./release.sh -s <IP:PORT>
  3. Pair a new wireless session first:
       ./release.sh --pair <PAIR_IP:PORT> <6_DIGIT_CODE>
     then run:
       ./release.sh -s <CONNECT_IP:PORT>
EOF
    exit 1
fi

log "Using ADB device: $TARGET"
adb devices -l | grep -F "$TARGET" || true

# 3. Install (-r preserves existing Room DB / user data), launch & verify
log "Clearing crash/SQLite logcat buffer"
adb -s "$TARGET" logcat -c

log "Installing $APK_PATH (preserving app data)"
adb -s "$TARGET" install -r "$APK_PATH"

log "Launching $ACTIVITY"
adb -s "$TARGET" shell am start -W -n "$ACTIVITY"

sleep 1.5
PID="$(adb -s "$TARGET" shell pidof "$PACKAGE" | tr -d '\r' || true)"
if [[ -z "$PID" ]]; then
    adb -s "$TARGET" logcat -d -s AndroidRuntime:E SQLiteLog:E >&2 || true
    die "Process $PACKAGE is not running after launch"
fi
log "Running PID: $PID"

CRASH_LOG="$(adb -s "$TARGET" logcat -d -s AndroidRuntime:E SQLiteLog:E | grep -v '^--------- beginning of ' || true)"
if [[ -n "$CRASH_LOG" ]]; then
    printf '\n%s\n' "$CRASH_LOG" >&2
    die "Detected AndroidRuntime or SQLiteLog errors after launch"
fi

log "Release verified cleanly (0 AndroidRuntime/SQLiteLog errors)"
