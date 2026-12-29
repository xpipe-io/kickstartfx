package io.abc_def.kickstart_fx.issue;

import io.abc_def.kickstart_fx.comp.RegionBuilder;
import io.abc_def.kickstart_fx.comp.base.ModalButton;
import io.abc_def.kickstart_fx.comp.base.ModalOverlay;
import io.abc_def.kickstart_fx.core.AppFontSizes;
import io.abc_def.kickstart_fx.core.mode.AppOperationMode;
import io.abc_def.kickstart_fx.core.window.AppDialog;
import io.abc_def.kickstart_fx.platform.LabelGraphic;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.TextArea;
import javafx.scene.layout.Region;

import org.apache.commons.lang3.exception.ExceptionUtils;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.concurrent.atomic.AtomicReference;

public class ErrorHandlerDialog {

    public static void showAndWait(ErrorEvent event) {
        // There might be unfortunate freezes when there are errors on the platform
        // thread on startup
        if (Platform.isFxApplicationThread() && AppOperationMode.isInStartup()) {
            ErrorAction.ignore().handle(event);
            return;
        }

        try {
            var modal = new AtomicReference<ModalOverlay>();
            var comp = new ErrorHandlerComp(event, () -> {
                AppDialog.closeDialog(modal.get());
            });
            comp.prefWidth(event.getThrowable() != null ? 600 : 500);
            var headerId = event.isTerminal() ? "terminalErrorOccured" : "errorOccured";
            var errorModal = ModalOverlay.of(headerId, comp, new LabelGraphic.NodeGraphic(() -> {
                var graphic = new FontIcon("mdomz-warning");
                graphic.getStyleClass().add("graphic");
                graphic.getStyleClass().add("error");
                return graphic;
            }));
            if (event.getThrowable() != null && event.isReportable()) {
                errorModal.addButton(new ModalButton(
                        "stackTrace",
                        () -> {
                            var detailsModal = ModalOverlay.of("errorDetails", RegionBuilder.of(() -> {
                                var content = createStrackTraceContent(event);
                                content.setPrefWidth(650);
                                content.setPrefHeight(750);
                                return content;
                            }));
                            detailsModal.show();
                        },
                        false,
                        false));
            }
            if (event.isReportable()) {
                errorModal.addButton(new ModalButton(
                        "report",
                        () -> {
                            if (UserReportComp.show(event, false)) {
                                comp.getTakenAction().setValue(ErrorAction.ignore());
                                errorModal.close();
                            }
                        },
                        false,
                        false));
                errorModal.addButtonBarComp(RegionBuilder.hspacer());
            }
            var hasCustomActions = !event.getCustomActions().isEmpty() || event.getLink() != null;
            var hideOk = hasCustomActions;
            if (!hideOk) {
                errorModal.addButton(ModalButton.ok());
            }
            modal.set(errorModal);
            AppDialog.showAndWait(modal.get());
            if (comp.getTakenAction().getValue() == null) {
                ErrorAction.ignore().handle(event);
                comp.getTakenAction().setValue(ErrorAction.ignore());
            }
        } catch (Throwable t) {
            ErrorAction.ignore().handle(ErrorEventFactory.fromThrowable(t).build());
            ErrorAction.ignore().handle(event);
            return;
        }
    }

    private static Region createStrackTraceContent(ErrorEvent event) {
        if (event.getThrowable() != null) {
            var stackTrace = ExceptionUtils.getStackTrace(event.getThrowable()).replace("\t", "");
            var tf = new TextArea(stackTrace);
            AppFontSizes.xs(tf);
            tf.setWrapText(false);
            tf.setEditable(false);
            tf.setPadding(new Insets(10, 0, 10, 0));
            return tf;
        }

        return new Region();
    }
}
