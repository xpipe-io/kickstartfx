package io.abc_def.kickstart_fx.comp.base;

import io.abc_def.kickstart_fx.comp.RegionBuilder;
import io.abc_def.kickstart_fx.core.AppI18n;
import io.abc_def.kickstart_fx.platform.Listeners;
import io.abc_def.kickstart_fx.platform.PlatformThread;
import io.abc_def.kickstart_fx.util.Translatable;

import javafx.application.Platform;
import javafx.beans.property.Property;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.scene.control.ComboBox;
import javafx.util.StringConverter;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class ChoiceComp<T> extends RegionBuilder<ComboBox<T>> {

    Property<T> value;
    ObservableValue<Map<T, ObservableValue<String>>> range;
    boolean includeNone;

    public ChoiceComp(Property<T> value, Map<T, ObservableValue<String>> range, boolean includeNone) {
        this.value = value;
        this.range = new SimpleObjectProperty<>(range);
        this.includeNone = includeNone;
    }

    public static <T extends Translatable> ChoiceComp<T> ofTranslatable(
            Property<T> value, List<T> range, boolean includeNone) {
        var map = range.stream()
                .collect(
                        Collectors.toMap(o -> o, Translatable::toTranslatedString, (v1, v2) -> v2, LinkedHashMap::new));
        return new ChoiceComp<>(value, map, includeNone);
    }

    private static <T> StringConverter<T> createConverter(ObservableValue<Map<T, ObservableValue<String>>> range) {
        return new StringConverter<>() {
            @Override
            public String toString(T object) {
                if (object == null) {
                    return AppI18n.get("none");
                }

                var found = range.getValue().get(object);
                if (found == null) {
                    return "";
                }

                return found.getValue();
            }

            @Override
            public T fromString(String string) {
                throw new UnsupportedOperationException();
            }
        };
    }

    @Override
    public ComboBox<T> createSimple() {
        var cb = new ComboBox<T>();

        var range = this.range;
        Supplier<StringConverter<T>> converter = () -> createConverter(range);
        cb.setConverter(converter.get());

        // Reset converter on language change to force an update
        // This does not work properly in older JFX versions, see JDK-8384006
        Listeners.subscribeWeak(cb, AppI18n.activeLanguage(), (box, v) -> {
            Platform.runLater(() -> {
                box.setConverter(converter.get());
            });
        });

        var includeNone = this.includeNone;
        Listeners.subscribeWeak(cb, range, (box, c) -> {
            var list = FXCollections.observableArrayList(c.keySet());
            if (!list.contains(null) && includeNone) {
                list.add(null);
            }

            box.getItems().setAll(list);
        });

        var value = this.value;
        cb.valueProperty().addListener((observable, oldValue, newValue) -> {
            value.setValue(newValue);
        });
        Listeners.subscribeWeak(cb, value, (box, val) -> {
            PlatformThread.runLaterIfNeeded(() -> box.valueProperty().set(val));
        });

        cb.getStyleClass().add("choice-comp");
        cb.setMaxWidth(10000);
        return cb;
    }
}
