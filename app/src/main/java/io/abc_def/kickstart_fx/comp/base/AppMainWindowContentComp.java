package io.abc_def.kickstart_fx.comp.base;

import io.abc_def.kickstart_fx.comp.RegionBuilder;
import io.abc_def.kickstart_fx.comp.SimpleRegionBuilder;
import io.abc_def.kickstart_fx.core.*;
import io.abc_def.kickstart_fx.core.window.AppDialog;
import io.abc_def.kickstart_fx.core.window.AppMainWindow;
import io.abc_def.kickstart_fx.issue.TrackEvent;
import io.abc_def.kickstart_fx.platform.AccessibilityHelper;
import io.abc_def.kickstart_fx.platform.BindingsHelper;
import io.abc_def.kickstart_fx.platform.Listeners;
import io.abc_def.kickstart_fx.platform.ColorHelper;
import io.abc_def.kickstart_fx.prefs.AppPrefs;

import javafx.animation.*;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.ListChangeListener;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.Window;

public class AppMainWindowContentComp extends SimpleRegionBuilder {

    private final Stage stage;

    public AppMainWindowContentComp(Stage stage) {
        this.stage = stage;
    }

    @Override
    protected Region createSimple() {
        var overlay = AppDialog.getModalOverlays();
        var loaded = AppMainWindow.getLoadedContent();
        var sidebarPresent = new SimpleBooleanProperty();
        var bg = RegionBuilder.of(() -> {
            var loadingIcon = new ImageView();
            loadingIcon.setFitWidth(80);
            loadingIcon.setFitHeight(80);

            var dark =
                    AppPrefs.get() != null && AppPrefs.get().theme().getValue().isDark();
            loadingIcon.setOpacity(dark ? 0.95 : 0.93);

            var color = AppPrefs.get() != null
                    ? ColorHelper.withOpacity(
                            AppPrefs.get().theme().getValue().getEmphasisColor().get(), dark ? 0.7 : 0.85)
                    : Color.TRANSPARENT;
            DropShadow shadow = new DropShadow();
            shadow.setRadius(10);
            shadow.setColor(color);

            var loadingAnimation = new AnimationTimer() {

                long offset;

                @Override
                public void handle(long now) {
                    // Increment offset as we are always having 60fps
                    // Prevents animation jumps when the animation timer isn't called for a long time
                    offset += 1000 / 60;

                    // Move shadow in a circle
                    var rad = -(offset % 1300.0) / 1300.0 * 2 * Math.PI;
                    var x = Math.sin(rad);
                    var y = Math.cos(rad);
                    shadow.setOffsetX(x * 3);
                    shadow.setOffsetY(y * 3);
                }
            };

            var animate = !AccessibilityHelper.isReducedMotion();
            if (animate) {
                loadingIcon.setEffect(shadow);
                loadingAnimation.start();
            }

            // This allows for assigning logos even if AppImages has not been initialized yet
            var dir = "img/loading/";
            AppResources.with(AppResources.MAIN_MODULE, dir, path -> {
                var image = AppPrefs.get() != null
                                && AppPrefs.get().theme().getValue().isDark()
                        ? path.resolve("loading-160-dark.png")
                        : path.resolve("loading-160.png");
                loadingIcon.setImage(AppImages.loadImage(image));
            });

            var version = new LabelComp(
                    (AppNames.ofCurrent().getName()) + " " + AppProperties.get().getVersion());
            version.apply(struc -> {
                AppFontSizes.apply(struc, appFontSizes -> "15");
                struc.setOpacity(0.65);
            });

            var text = new LabelComp(AppMainWindow.getLoadingText());
            text.apply(struc -> {
                struc.setOpacity(0.8);
            });

            var loadingVbox = new VBox(
                    RegionBuilder.vspacer().build(),
                    loadingIcon,
                    RegionBuilder.vspacer(19).build(),
                    version.build(),
                    RegionBuilder.vspacer().build(),
                    text.build(),
                    RegionBuilder.vspacer(20).build());
            loadingVbox.setAlignment(Pos.CENTER);

            var pane = new StackPane(loadingVbox);
            pane.setAlignment(Pos.TOP_LEFT);
            pane.getStyleClass().add("background");

            // The loaded content property is global, so it must not keep the window content alive
            BindingsHelper.preserve(pane, sidebarPresent);
            Listeners.subscribeWeak(pane, sidebarPresent, loaded, (p, present, struc) -> {
                if (struc != null) {
                    TrackEvent.info("Window content node set");
                    struc.prepareAddition();
                    p.getStyleClass().remove("background");
                    loadingAnimation.stop();
                    // The loading box is the only child at this point
                    p.getChildren().setAll(struc.get());
                    present.set(true);
                    struc.show();
                    TrackEvent.info("Window content node shown");
                }
            });

            overlay.addListener((ListChangeListener<? super ModalOverlay>) c -> {
                if (c.next() && c.wasAdded() && c.getAddedSubList().stream().anyMatch(o -> o != null)) {
                    // The window might already be reset during shutdown
                    var mainWindow = AppMainWindow.get();
                    if (mainWindow != null) {
                        mainWindow.focus(false);
                    }

                    // Close blocking modal windows
                    var childWindows = Window.getWindows().stream()
                            .filter(window -> window instanceof Stage s && stage.equals(s.getOwner()))
                            .toList();
                    childWindows.forEach(window -> {
                        ((Stage) window).close();
                    });
                }
            });

            return pane;
        });

        var modal = new ModalOverlayStackComp(bg);
        var r = modal.build();
        var p = r.lookupAll(".modal-overlay-stack-element");
        sidebarPresent.subscribe(v -> {
            if (v) {
                p.forEach(node -> {
                    node.pseudoClassStateChanged(PseudoClass.getPseudoClass("loaded"), true);
                });
            }
        });

        return r;
    }
}
