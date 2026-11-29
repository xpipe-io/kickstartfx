package io.abc_def.kickstart_fx.prefs;

import io.abc_def.kickstart_fx.comp.RegionBuilder;
import io.abc_def.kickstart_fx.comp.base.ButtonComp;
import io.abc_def.kickstart_fx.comp.base.ChoiceComp;
import io.abc_def.kickstart_fx.comp.base.HorizontalComp;
import io.abc_def.kickstart_fx.comp.base.IntFieldComp;
import io.abc_def.kickstart_fx.core.AppI18n;
import io.abc_def.kickstart_fx.core.AppTheme;
import io.abc_def.kickstart_fx.platform.LabelGraphic;
import io.abc_def.kickstart_fx.platform.OptionsBuilder;
import io.abc_def.kickstart_fx.util.Hyperlinks;
import io.abc_def.kickstart_fx.util.OsType;

import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.control.ListCell;
import javafx.scene.control.Slider;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;

import atlantafx.base.controls.ProgressSliderSkin;
import atlantafx.base.theme.Styles;
import org.int4.fx.builders.common.AbstractRegionBuilder;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

public class AppearanceCategory extends AppPrefsCategory {

    public static OptionsBuilder themeChoice() {
        var prefs = AppPrefs.get();
        var c = ChoiceComp.ofTranslatable(prefs.theme, AppTheme.Theme.ALL, false)
                .style("theme-switcher");
        c.apply(struc -> {
            Supplier<ListCell<AppTheme.Theme>> cell = () -> new ListCell<>() {
                @Override
                protected void updateItem(AppTheme.Theme theme, boolean empty) {
                    super.updateItem(theme, empty);
                    if (theme == null) {
                        setText(null);
                        setGraphic(null);
                        return;
                    }

                    setText(theme.toTranslatedString().getValue());

                    var b = new Rectangle(8, 8);
                    b.setArcWidth(theme.getDisplayBorderRadius());
                    b.setArcHeight(theme.getDisplayBorderRadius());
                    b.getStyleClass().add("dot");
                    b.setFill(theme.getBaseColor());

                    var d = new Rectangle(10, 10);
                    d.setArcWidth(theme.getDisplayBorderRadius() + 2);
                    d.setArcHeight(theme.getDisplayBorderRadius() + 2);
                    d.getStyleClass().add("dot");
                    d.setFill(theme.getBorderColor());

                    var s = new StackPane(d, b);
                    setGraphic(s);
                    setGraphicTextGap(8);
                }
            };
            struc.setButtonCell(cell.get());
            struc.setCellFactory(themeListView -> {
                return cell.get();
            });
        });
        c.maxWidth(300.0);
        return new OptionsBuilder().pref(prefs.theme).addComp(c, prefs.theme);
    }

    public static OptionsBuilder languageChoice() {
        var prefs = AppPrefs.get();
        var c = ChoiceComp.ofTranslatable(prefs.language, Arrays.asList(SupportedLocale.values()), false);
        c.maxWidth(300.0);
        c.apply(cb -> HBox.setHgrow(cb, Priority.ALWAYS));
        var visit = new ButtonComp(AppI18n.observable("translate"), new FontIcon("mdi2w-web"), () -> {
            Hyperlinks.open(Hyperlinks.TRANSLATE);
        });
        var h = new HorizontalComp(List.of(c, visit)).apply(struc -> {
            struc.setAlignment(Pos.CENTER_LEFT);
            struc.setSpacing(10);
        });
        return new OptionsBuilder().pref(prefs.language).addComp(h, prefs.language);
    }

    @Override
    public String getId() {
        return "appearance";
    }

    @Override
    protected LabelGraphic getIcon() {
        return new LabelGraphic.IconGraphic("mdi2b-brush");
    }

    @Override
    public AbstractRegionBuilder<?, ?> create() {
        var prefs = AppPrefs.get();
        return new OptionsBuilder()
                .addTitle("uiOptions")
                .sub(new OptionsBuilder()
                        .sub(languageChoice())
                        .sub(themeChoice())
                        .pref(prefs.performanceMode)
                        .addToggle(prefs.performanceMode)
                        .pref(prefs.uiScale)
                        .addComp(
                                new IntFieldComp(prefs.uiScale).maxWidth(100).apply(struc -> {
                                    struc.setPromptText("100");
                                }),
                                prefs.uiScale)
                        .hide(new SimpleBooleanProperty(OsType.ofLocal() == OsType.MACOS))
                        .pref(prefs.useSystemFont)
                        .addToggle(prefs.useSystemFont))
                .addTitle("windowOptions")
                .sub(new OptionsBuilder()
                        .pref(prefs.windowOpacity)
                        .addComp(
                                RegionBuilder.of(() -> {
                                            var s = new Slider(0.3, 1.0, prefs.windowOpacity.get());
                                            s.getStyleClass().add(Styles.SMALL);
                                            s.valueProperty().addListener((obs, o, n) -> prefs.windowOpacity.set(n.doubleValue()));
                                            s.setSkin(new ProgressSliderSkin(s));
                                            return s;
                                        })
                                        .maxWidth(550.0),
                                prefs.windowOpacity)
                        .pref(prefs.saveWindowLocation)
                        .addToggle(prefs.saveWindowLocation)
                        .pref(prefs.focusWindowOnNotifications)
                        .addToggle(prefs.focusWindowOnNotifications))
                .buildComp();
    }
}
