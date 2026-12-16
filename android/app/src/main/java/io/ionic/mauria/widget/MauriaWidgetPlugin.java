package io.ionic.mauria.widget;

import android.content.Context;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * Pont Webapp -> widgets natifs.
 *
 * - {@code MauriaWidget.update({ lessons })}  : planning (cf. {@link PlanningWidgetProvider})
 * - {@code MauriaWidget.updateGrades({ ... })} : synthese des notes (cf. {@link GradesWidgetProvider})
 * - {@code MauriaWidget.updateTheme({ theme })} : theme choisi (cf. {@link WidgetTheme})
 * - {@code MauriaWidget.updateLanguage({ language })} : langue de l'app (cf. {@link WidgetLocale})
 *
 * Chaque page de la Webapp appelle la methode correspondante des que ses
 * donnees changent. On persiste le payload puis on rafraichit le widget.
 */
@CapacitorPlugin(name = "MauriaWidget")
public class MauriaWidgetPlugin extends Plugin {

    @PluginMethod
    public void update(PluginCall call) {
        Context ctx = getContext().getApplicationContext();

        JSArray lessons = call.getArray("lessons");
        JSObject payload = new JSObject();
        payload.put("lessons", lessons != null ? lessons : new JSArray());

        if (!WidgetRepository.save(ctx, payload.toString())) {
            call.reject("invalid payload");
            return;
        }

        PlanningWidgetProvider.refreshAll(ctx);
        call.resolve();
    }

    /** Theme de la Webapp : redessine les trois widgets avec la nouvelle palette. */
    @PluginMethod
    public void updateTheme(PluginCall call) {
        Context ctx = getContext().getApplicationContext();

        if (!WidgetTheme.save(ctx, call.getString("theme"))) {
            call.reject("invalid theme");
            return;
        }

        PlanningWidgetProvider.refreshAll(ctx);   // entraine la vue semaine
        GradesWidgetProvider.refreshAll(ctx);
        call.resolve();
    }

    /** Langue de la Webapp : redessine les trois widgets avec les nouveaux libelles. */
    @PluginMethod
    public void updateLanguage(PluginCall call) {
        Context ctx = getContext().getApplicationContext();

        if (!WidgetLocale.save(ctx, call.getString("language"))) {
            call.reject("invalid language");
            return;
        }

        PlanningWidgetProvider.refreshAll(ctx);   // entraine la vue semaine
        GradesWidgetProvider.refreshAll(ctx);
        call.resolve();
    }

    @PluginMethod
    public void updateGrades(PluginCall call) {
        Context ctx = getContext().getApplicationContext();

        if (!GradesRepository.save(ctx, call.getData().toString())) {
            call.reject("invalid payload");
            return;
        }

        GradesWidgetProvider.refreshAll(ctx);
        call.resolve();
    }
}
