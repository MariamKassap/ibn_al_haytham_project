package client;

import java.util.function.Consumer;

import common.Request;
import common.Response;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.scene.Cursor;
import javafx.scene.Scene;

/**
 * Runs network calls OFF the JavaFX Application Thread.
 *
 * If we called ServerConnection.send() directly inside a button handler, the window would freeze
 * until the server answers. Instead:
 *   1) a background thread sends the request and waits,
 *   2) when the answer arrives, JavaFX runs our code back on the UI thread (Task's onSucceeded
 *      already runs on the FX thread, same idea as Platform.runLater).
 */
public final class Async {
    private Async() {}

    /** Send a request; on OK run onSuccess, on ERROR show the server's message. */
    public static void call(Request request, Consumer<Response> onSuccess) {
        call(request, onSuccess, null);
    }

    /** Same, plus onError for screens that want their own error handling (e.g. login label). */
    public static void call(Request request, Consumer<Response> onSuccess, Consumer<String> onError) {
        Task<Response> task = new Task<>() {
            @Override
            protected Response call() throws Exception {
                return ServerConnection.get().send(request);          // background thread
            }
        };

        setBusy(true);
        task.setOnSucceeded(e -> {                                    // back on FX thread
            setBusy(false);
            Response r = task.getValue();
            if (r.isOk()) {
                onSuccess.accept(r);
            } else if (onError != null) {
                onError.accept(r.getMessage());
            } else {
                UI.error(r.getMessage());
            }
        });
        task.setOnFailed(e -> {                                       // network problem
            setBusy(false);
            String msg = task.getException().getMessage();
            if (onError != null) onError.accept(msg); else UI.error(msg);
        });

        Thread t = new Thread(task, "network-" + request.getCommand());
        t.setDaemon(true);   // don't keep the app alive after the window closes
        t.start();
    }

    /** Small touch: show a "wait" cursor while a request is running. */
    private static int running = 0;

    private static void setBusy(boolean busy) {
        running += busy ? 1 : -1;
        Platform.runLater(() -> {
            Scene s = ClientMain.scene();
            if (s != null) s.setCursor(running > 0 ? Cursor.WAIT : Cursor.DEFAULT);
        });
    }
}
