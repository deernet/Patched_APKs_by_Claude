package tvbrowser;

import app.morphe.patcher.extensions.InstructionExtensions;
import app.morphe.patcher.patch.AppTarget;
import app.morphe.patcher.patch.BytecodePatch;
import app.morphe.patcher.patch.BytecodePatchContext;
import app.morphe.patcher.patch.Compatibility;
import app.morphe.patcher.patch.PatchKt;
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass;
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod;
import kotlin.Unit;

import java.io.InputStream;
import java.util.Collections;
import java.util.List;

/**
 * Makes Cromite usable with a TV remote: a D-pad pointer in the browser and a bold selection
 * outline everywhere else. The work is done by the extension (app.morphe.extension.tvbrowser.TvBrowser);
 * this patch adds it to the app and calls it from the browser activity's onCreate.
 */
public final class TvBrowserPatch {
    private TvBrowserPatch() {
    }

    private static final String CROMITE_PACKAGE = "org.cromite.cromite";
    /** Kept by name in every Chromium build: the manifest points at it. Its superclasses are obfuscated. */
    private static final String MAIN_ACTIVITY = "Lorg/chromium/chrome/browser/ChromeTabbedActivity;";
    private static final String HOOK =
            "invoke-static/range {p0 .. p0}, Lapp/morphe/extension/tvbrowser/TvBrowser;->onActivityCreated(Landroid/app/Activity;)V";

    public static final BytecodePatch tvBrowserRemotePatch = PatchKt.bytecodePatch(
            "TV remote pointer",
            "Makes the browser usable with a TV remote: the D-pad moves an on-screen pointer, OK clicks, "
                    + "holding OK opens the link menu, and pushing the pointer against the screen edge scrolls. "
                    + "Menus and settings get a clear selection outline. Only active on Android TV devices.",
            true,
            builder -> {
                builder.compatibleWith(new Compatibility(CROMITE_PACKAGE, "Cromite", "",
                        null, (Integer) null, null,
                        Collections.singletonList(new AppTarget(null, Collections.emptyMap(), false, null, null)),
                        null));
                builder.extendWith(() -> {
                    InputStream in = TvBrowserPatch.class.getResourceAsStream("/extensions/tvbrowser/tvbrowser.mpe");
                    if (in == null) throw new IllegalStateException("tvbrowser.mpe is missing from the patch bundle");
                    return in;
                });
                builder.execute(context -> {
                    hookOnCreate(context);
                    return Unit.INSTANCE;
                });
                return Unit.INSTANCE;
            });

    /** Inserts the hook at the start of the first onCreate(Bundle) up the browser activity's class chain. */
    private static void hookOnCreate(BytecodePatchContext context) {
        String type = MAIN_ACTIVITY;
        while (type != null && !type.startsWith("Landroid/") && !type.startsWith("Landroidx/")) {
            MutableClass clazz = context.mutableClassDefByOrNull(type);
            if (clazz == null) break;
            for (MutableMethod method : clazz.getMethods()) {
                if (!method.getName().equals("onCreate")) continue;
                List<? extends CharSequence> params = method.getParameterTypes();
                if (params.size() == 1 && params.get(0).toString().equals("Landroid/os/Bundle;")
                        && method.getImplementation() != null) {
                    InstructionExtensions.INSTANCE.addInstruction(method, 0, HOOK);
                    return;
                }
            }
            type = clazz.getSuperclass();
        }
        throw new IllegalStateException("Could not find onCreate(Bundle) for " + MAIN_ACTIVITY);
    }
}
