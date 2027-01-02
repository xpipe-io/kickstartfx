package io.abc_def.kickstart_fx.comp.base;

import io.abc_def.kickstart_fx.comp.RegionBuilder;
import io.abc_def.kickstart_fx.core.AppFontSizes;
import io.abc_def.kickstart_fx.core.AppI18n;
import io.abc_def.kickstart_fx.core.AppLayoutModel;
import io.abc_def.kickstart_fx.core.mode.AppOperationMode;
import io.abc_def.kickstart_fx.platform.Listeners;
import io.abc_def.kickstart_fx.platform.PlatformThread;
import io.abc_def.kickstart_fx.update.AppDistributionType;
import io.abc_def.kickstart_fx.update.UpdateAvailableDialog;
import io.abc_def.kickstart_fx.util.ThreadHelper;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.Property;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import lombok.AllArgsConstructor;
import org.int4.fx.builders.common.AbstractRegionBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;

@AllArgsConstructor
public class SideMenuBarComp extends RegionBuilder<VBox> {

    private final Property<AppLayoutModel.Entry> value;
    private final List<AppLayoutModel.Entry> entries;
    private final ObservableList<AppLayoutModel.QueueEntry> queueEntries;

    @Override
    protected VBox createSimple() {
        var vbox = new VBox();
        vbox.setFillWidth(true);

        for (AppLayoutModel.Entry e : entries) {
            var b = new IconButtonComp(e.icon(), () -> {
                // Don't allow switching prior to startup
                if (AppOperationMode.isInStartup() || AppOperationMode.isInShutdown()) {
                    return;
                }

                if (e.action() != null) {
                    e.action().run();
                    return;
                }

                value.setValue(e);
            });
            b.apply(struc -> {
                Tooltip.install(struc, TooltipHelper.create(e.name(), null));
                struc.accessibleTextProperty().bind(e.name());
            });

            var stack = createStyle(e, b);
            vbox.getChildren().add(stack.build());
        }

        {
            // The button is only shown if an update was already found, so no need to check again
            var b = new IconButtonComp("mdi2u-update", () -> UpdateAvailableDialog.showIfNeeded(false, false));
            b.apply(struc -> {
                var name = AppI18n.observable("updateAvailableTooltip");
                Tooltip.install(struc, TooltipHelper.create(name, null));
                struc.accessibleTextProperty().bind(name);
            });
            var stack = createStyle(null, b);
            stack.invisible(Bindings.createBooleanBinding(
                    () -> {
                        return AppDistributionType.get()
                                        .getUpdateHandler()
                                        .getLastUpdateCheckResult()
                                        .getValue()
                                == null;
                    },
                    AppDistributionType.get().getUpdateHandler().getLastUpdateCheckResult()));
            vbox.getChildren().add(stack.build());
        }

        var filler = new Button();
        filler.setDisable(true);
        filler.setMaxHeight(3000);
        vbox.getChildren().add(filler);
        VBox.setVgrow(filler, Priority.ALWAYS);
        vbox.getStyleClass().add("sidebar-comp");

        var queueButtons = new VBox();
        BiConsumer<VBox, List<? extends AppLayoutModel.QueueEntry>> update = (qb, l) -> {
            qb.getChildren().clear();
            for (int i = l.size() - 1; i >= 0; i--) {
                var item = l.get(i);
                var b = new IconButtonComp(item.getIcon(), null);
                b.apply(struc -> {
                    var tt = TooltipHelper.create(item.getName(), null);
                    tt.setShowDelay(Duration.millis(50));
                    Tooltip.install(struc, tt);
                    struc.accessibleTextProperty().bind(item.getName());

                    struc.setOnAction(e -> {
                        struc.setDisable(true);
                        ThreadHelper.runAsync(() -> {
                            try {
                                item.getAction().run();
                            } finally {
                                Platform.runLater(() -> {
                                    queueEntries.remove(item);
                                });
                            }
                        });
                        e.consume();
                    });
                });
                var stack = createStyle(null, b);
                qb.getChildren().add(stack.build());
            }
        };

        update.accept(queueButtons, new ArrayList<>(queueEntries));
        Listeners.listenListWeak(queueButtons, queueEntries, (qb, list) -> {
            var l = new ArrayList<>(list);
            PlatformThread.runLaterIfNeeded(() -> {
                update.accept(qb, l);
            });
        });
        vbox.getChildren().add(queueButtons);
        vbox.setMinHeight(0);
        vbox.setPrefHeight(0);

        return vbox;
    }

    private AbstractRegionBuilder<?, ?> createStyle(AppLayoutModel.Entry e, IconButtonComp b) {
        var selected = PseudoClass.getPseudoClass("selected");

        b.apply(struc -> {
            AppFontSizes.lg(struc);
            struc.setAlignment(Pos.CENTER);

            struc.pseudoClassStateChanged(selected, Objects.equals(value.getValue(), e));
            if (e == null) {
                return;
            }

            Listeners.listenWeak(struc, value, (s, n) -> {
                PlatformThread.runLaterIfNeeded(() -> {
                    s.pseudoClassStateChanged(selected, Objects.equals(n, e));
                });
            });
        });

        var selectedBorder = Bindings.createObjectBinding(
                () -> {
                    var c = Platform.getPreferences()
                            .getAccentColor()
                            .desaturate()
                            .desaturate();
                    return new Background(new BackgroundFill(c, new CornerRadii(8), new Insets(16, 2, 16, 1)));
                },
                Platform.getPreferences().accentColorProperty());
        var hoverBorder = Bindings.createObjectBinding(
                () -> {
                    var c = Platform.getPreferences()
                            .getAccentColor()
                            .darker()
                            .desaturate()
                            .desaturate();
                    return new Background(new BackgroundFill(c, new CornerRadii(8), new Insets(16, 2, 16, 1)));
                },
                Platform.getPreferences().accentColorProperty());
        var noneBorder = Bindings.createObjectBinding(
                () -> {
                    return Background.fill(Color.TRANSPARENT);
                },
                Platform.getPreferences().accentColorProperty());

        var indicator = RegionBuilder.empty().style("indicator");
        var stack = new StackComp(List.of(indicator, b)).apply(struc -> struc.setAlignment(Pos.CENTER_LEFT));
        stack.apply(struc -> {
            var indicatorRegion = (Region) struc.getChildren().getFirst();
            var buttonRegion = (Region) struc.getChildren().get(1);
            indicatorRegion.setMaxWidth(7);
            indicatorRegion.prefHeightProperty().bind(buttonRegion.heightProperty());
            indicatorRegion
                    .backgroundProperty()
                    .bind(Bindings.createObjectBinding(
                            () -> {
                                if (Objects.equals(value.getValue(), e)) {
                                    return selectedBorder.get();
                                }

                                if (struc.isHover()) {
                                    return hoverBorder.get();
                                }

                                return noneBorder.get();
                            },
                            struc.hoverProperty(),
                            value,
                            hoverBorder,
                            selectedBorder,
                            noneBorder));
        });
        return stack;
    }
}
