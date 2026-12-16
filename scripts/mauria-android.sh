#!/usr/bin/env bash
# Helper tout-en-un pour le dev natif de Mauria sur l'émulateur Android.
#
#   ./scripts/mauria-android.sh up        Démarre l'émulateur "mauria" (si besoin),
#                                         attend le boot, build + install + lance l'app.
#   ./scripts/mauria-android.sh update    Rebuild le natif (widget, plugins…),
#                                         réinstalle par-dessus et rafraîchit le widget.
#   ./scripts/mauria-android.sh widget    Rafraîchit juste le widget (aucun build).
#   ./scripts/mauria-android.sh fresh     Redémarre l'émulateur sans snapshot puis "up".
#
# Note : l'app charge https://app.mauria.fr (capacitor.config.json), donc une modif
# de la Webapp n'est visible qu'une fois déployée en prod. Seul le code NATIF
# (dossier android/) a besoin de "update".
set -euo pipefail

export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk}"
EMULATOR="$ANDROID_HOME/emulator/emulator"
ADB="$(command -v adb || echo "$ANDROID_HOME/platform-tools/adb")"
AVD="mauria"
APP_ID="io.ionic.mauria"
WIDGET="$APP_ID/$APP_ID.widget.PlanningWidgetProvider"
PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

start_emulator() {
    local fresh="${1:-}"
    if [[ "$fresh" == "fresh" ]]; then
        echo ">> Kill émulateur en cours…"
        "$ADB" emu kill 2>/dev/null || true
        pkill -f "emulator -avd $AVD" 2>/dev/null || true
        sleep 2
    fi
    if "$ADB" devices | grep -q "emulator-"; then
        echo ">> Émulateur déjà lancé."
    else
        echo ">> Démarrage de l'émulateur $AVD…"
        local extra=()
        [[ "$fresh" == "fresh" ]] && extra=(-no-snapshot-load)
        nohup "$EMULATOR" -avd "$AVD" -gpu host -cores 4 -memory 4096 "${extra[@]}" \
            >/tmp/mauria-emulator.log 2>&1 &
    fi
    echo ">> Attente du boot…"
    "$ADB" wait-for-device
    until [[ "$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == "1" ]]; do
        sleep 1
    done
    echo ">> Émulateur prêt."
}

refresh_widget() {
    echo ">> Rafraîchissement du widget…"
    "$ADB" shell am broadcast -a "$APP_ID.widget.REFRESH" -n "$WIDGET" >/dev/null
}

case "${1:-up}" in
    up)
        start_emulator
        cd "$PROJECT_DIR"
        npx cap run android --target "$AVD"
        ;;
    fresh)
        start_emulator fresh
        cd "$PROJECT_DIR"
        npx cap run android --target "$AVD"
        ;;
    update)
        start_emulator
        cd "$PROJECT_DIR/android"
        ./gradlew installDebug
        "$ADB" shell monkey -p "$APP_ID" -c android.intent.category.LAUNCHER 1 >/dev/null
        refresh_widget
        ;;
    widget)
        refresh_widget
        ;;
    *)
        echo "Usage: $0 {up|update|widget|fresh}" >&2
        exit 1
        ;;
esac
