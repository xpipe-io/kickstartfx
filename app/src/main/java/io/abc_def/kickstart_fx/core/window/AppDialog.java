package io.abc_def.kickstart_fx.core.window;

import io.abc_def.kickstart_fx.comp.RegionBuilder;
import io.abc_def.kickstart_fx.comp.base.ModalButton;
import io.abc_def.kickstart_fx.comp.base.ModalOverlay;
import io.abc_def.kickstart_fx.core.AppI18n;
import io.abc_def.kickstart_fx.core.mode.AppOperationMode;
import io.abc_def.kickstart_fx.issue.TrackEvent;
import io.abc_def.kickstart_fx.platform.PlatformInit;
import io.abc_def.kickstart_fx.platform.PlatformThread;
import io.abc_def.kickstart_fx.util.ThreadHelper;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;
import javafx.util.Duration;

import lombok.Getter;
import org.int4.fx.builders.common.AbstractRegionBuilder;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

public class AppDialog {

    @Getter
    private static final ObservableList<ModalOverlay> modalOverlays = FXCollections.observableArrayList();

    public static void closeDialog(ModalOverlay overlay) {
        hide(overlay);
    }

    public static List<ModalOverlay> getCurrentModalOverlays() {
        synchronized (modalOverlays) {
            return modalOverlays.stream().filter(Objects::nonNull).toList();
        }
    }

    public static void waitForAllDialogsClose() {
        while (!modalOverlays.isEmpty()) {
            ThreadHelper.sleep(10);
        }
    }

    private static void waitForDialogClose(ModalOverlay overlay) {
        while (modalOverlays.contains(overlay)) {
            ThreadHelper.sleep(10);
        }
    }

    public static void show(ModalOverlay o) {
        show(o, false);
    }

    public static void hide(ModalOverlay o) {
        PlatformThread.runLaterIfNeeded(() -> {
            synchronized (modalOverlays) {
                var index = modalOverlays.indexOf(o);
                if (index == -1) {
                    return;
                }

                // Never shift indices of other overlays as each index is bound to an overlay layer
                // Only trim trailing empty slots
                modalOverlays.set(index, null);
                while (!modalOverlays.isEmpty() && modalOverlays.getLast() == null) {
                    modalOverlays.removeLast();
                }
            }
        });
    }

    public static void showAndWait(ModalOverlay o) {
        show(o, true);
    }

    public static void show(ModalOverlay o, boolean wait) {
        // The main window is being disposed and must not be created again
        if (AppOperationMode.isInShutdown()) {
            return;
        }

        PlatformInit.init(true);
        AppMainWindow.init(true);

        if (!Platform.isFxApplicationThread()) {
            PlatformThread.runLaterIfNeededBlocking(() -> {
                synchronized (modalOverlays) {
                    modalOverlays.add(o);
                }
            });
            if (wait) {
                waitForDialogClose(o);
            }
            ThreadHelper.sleep(200);
        } else {
            var key = new Object();
            // The nested loop might not have been entered, and exiting a loop that does not exist fails
            var inNestedLoop = new AtomicBoolean();
            PlatformThread.runLaterIfNeededBlocking(() -> {
                synchronized (modalOverlays) {
                    modalOverlays.add(o);
                    modalOverlays.addListener(new ListChangeListener<>() {
                        @Override
                        public void onChanged(Change<? extends ModalOverlay> c) {
                            if (!c.getList().contains(o)) {
                                var transition = new PauseTransition(Duration.millis(200));
                                transition.setOnFinished(e -> {
                                    if (inNestedLoop.get()) {
                                        PlatformThread.exitNestedEventLoop(key);
                                    }
                                });
                                transition.play();
                                modalOverlays.removeListener(this);
                            }
                        }
                    });
                }
            });
            if (wait) {
                // Busy waiting on the platform thread would block the dialog from ever closing
                if (!Platform.canStartNestedEventLoop()) {
                    TrackEvent.warn("Unable to wait for dialog close as no nested event loop can be started");
                    return;
                }

                inNestedLoop.set(true);
                try {
                    PlatformThread.enterNestedEventLoop(key);
                } finally {
                    inNestedLoop.set(false);
                }
            }
        }
    }

    public static AbstractRegionBuilder<?, ?> dialogTextKey(String s) {
        return dialogText(AppI18n.observable(s));
    }

    public static AbstractRegionBuilder<?, ?> dialogText(String s) {
        return RegionBuilder.of(() -> {
                    var text = new Text(s);
                    text.getStyleClass().add("dialog-text");
                    var sp = new StackPane(text);
                    text.wrappingWidthProperty().bind(sp.prefWidthProperty());
                    return sp;
                })
                .prefWidth(450);
    }

    public static AbstractRegionBuilder<?, ?> dialogText(ObservableValue<String> s) {
        return RegionBuilder.of(() -> {
                    var text = new Text();
                    text.getStyleClass().add("dialog-text");
                    text.textProperty().bind(s);
                    var sp = new StackPane(text);
                    text.wrappingWidthProperty().bind(sp.prefWidthProperty());
                    return sp;
                })
                .prefWidth(450);
    }

    public static boolean confirm(String translationKey) {
        var confirmed = new AtomicBoolean(false);
        var content = dialogTextKey(translationKey + "Content");
        var modal = ModalOverlay.of(translationKey + "Title", content);
        modal.addButton(ModalButton.cancel());
        modal.addButton(ModalButton.ok(() -> confirmed.set(true)));
        showAndWait(modal);
        return confirmed.get();
    }

    public static boolean confirm(String titleKey, ObservableValue<String> content) {
        var confirmed = new AtomicBoolean(false);
        var modal = ModalOverlay.of(titleKey, dialogText(content));
        modal.addButton(ModalButton.cancel());
        modal.addButton(ModalButton.ok(() -> confirmed.set(true)));
        showAndWait(modal);
        return confirmed.get();
    }
}
