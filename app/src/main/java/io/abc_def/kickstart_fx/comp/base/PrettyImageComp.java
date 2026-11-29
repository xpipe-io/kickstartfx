package io.abc_def.kickstart_fx.comp.base;

import io.abc_def.kickstart_fx.comp.SimpleRegionBuilder;
import io.abc_def.kickstart_fx.core.AppImages;
import io.abc_def.kickstart_fx.issue.TrackEvent;
import io.abc_def.kickstart_fx.platform.Listeners;
import io.abc_def.kickstart_fx.platform.PlatformThread;
import io.abc_def.kickstart_fx.prefs.AppPrefs;

import javafx.beans.binding.Bindings;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.ObservableValue;
import javafx.geometry.Pos;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

import org.apache.commons.io.FilenameUtils;


public class PrettyImageComp extends SimpleRegionBuilder {

    private final ObservableValue<String> value;
    private final double width;
    private final double height;

    public PrettyImageComp(ObservableValue<String> value, double width, double height) {
        this.value = value;
        this.width = width;
        this.height = height;
    }

    @Override
    protected Region createSimple() {
        var storeIcon = new ImageView();
        var aspectRatioProperty = Bindings.createDoubleBinding(
                () -> {
                    if (storeIcon.getImage() == null) {
                        return 1.0;
                    }

                    return storeIcon.getImage().getWidth()
                            / storeIcon.getImage().getHeight();
                },
                storeIcon.imageProperty());
        var widthProperty = Bindings.createDoubleBinding(
                () -> {
                    boolean widthLimited = width / height < aspectRatioProperty.doubleValue();
                    if (widthLimited) {
                        return width;
                    } else {
                        return height * aspectRatioProperty.doubleValue();
                    }
                },
                aspectRatioProperty);
        var heightProperty = Bindings.createDoubleBinding(
                () -> {
                    boolean widthLimited = width / height < aspectRatioProperty.doubleValue();
                    if (widthLimited) {
                        return width / aspectRatioProperty.doubleValue();
                    } else {
                        return height;
                    }
                },
                aspectRatioProperty);
        var image = new SimpleStringProperty();
        var stack = new StackPane();

        storeIcon.setFocusTraversable(false);
        storeIcon
                .imageProperty()
                .bind(Bindings.createObjectBinding(
                        () -> {
                            if (image.get() == null) {
                                return null;
                            }

                            var value = image.getValue();
                            if (AppImages.hasNormalImage(value)) {
                                return AppImages.image(value);
                            } else if (AppImages.hasNormalImage(value.replace("-dark", ""))) {
                                return AppImages.image(value.replace("-dark", ""));
                            } else {
                                TrackEvent.withWarn("Image file not found")
                                        .tag("file", value)
                                        .handle();
                                return null;
                            }
                        },
                        image));
        storeIcon.fitWidthProperty().bind(widthProperty);
        storeIcon.fitHeightProperty().bind(heightProperty);
        storeIcon.setSmooth(true);
        stack.getChildren().add(storeIcon);

        var value = this.value;
        Listeners.subscribeWeak(stack, image, value, PrettyImageComp::update);
        if (AppPrefs.get() != null) {
            Listeners.listenWeak(stack, image, AppPrefs.get().theme(), (s, img, t) -> update(s, img, value.getValue()));
        }

        stack.setFocusTraversable(false);
        stack.setPrefWidth(width);
        stack.setMinWidth(width);
        stack.setPrefHeight(height);
        stack.setMinHeight(height);
        stack.setAlignment(Pos.CENTER);
        stack.getStyleClass().add("stack");
        return stack;
    }

    private static void update(StackPane stack, StringProperty image, String val) {
        PlatformThread.runLaterIfNeeded(() -> {
            var useDark = AppPrefs.get() != null
                    && AppPrefs.get().theme().getValue() != null
                    && AppPrefs.get().theme().getValue().isDark();
            var fixed = val != null
                    ? FilenameUtils.removeExtension(val) + (useDark ? "-dark" : "") + "."
                            + FilenameUtils.getExtension(val)
                    : null;
            image.set(fixed);

            stack.getChildren().getFirst().setVisible(val != null);
        });
    }
}
