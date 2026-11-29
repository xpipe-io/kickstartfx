package io.abc_def.kickstart_fx.comp.base;

import io.abc_def.kickstart_fx.comp.RegionStructure;
import io.abc_def.kickstart_fx.comp.RegionStructureBuilder;
import io.abc_def.kickstart_fx.core.AppLayoutModel;
import io.abc_def.kickstart_fx.page.PrefsPageComp;
import io.abc_def.kickstart_fx.platform.PlatformThread;
import io.abc_def.kickstart_fx.prefs.AppPrefs;
import io.abc_def.kickstart_fx.util.GlobalTimer;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.value.ObservableValue;
import javafx.scene.Node;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

import org.int4.fx.builders.common.AbstractRegionBuilder;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

public class AppLayoutComp extends RegionStructureBuilder<BorderPane, AppLayoutComp.Structure> {

    @Override
    protected Structure createBase() {
        var model = AppLayoutModel.get();
        Map<AbstractRegionBuilder<?, ?>, ObservableValue<Boolean>> map = model.getEntries().stream()
                .filter(entry -> entry.comp() != null)
                .collect(Collectors.toMap(
                        entry -> entry.comp(),
                        entry -> Bindings.createBooleanBinding(
                                () -> {
                                    return Objects.equals(model.getSelected().getValue(), entry);
                                },
                                model.getSelected()),
                        (v1, v2) -> v2,
                        LinkedHashMap::new));
        var multi = new MultiContentComp(true, map);
        multi.style("background");

        var pane = new BorderPane();
        var sidebar = new SideMenuBarComp(model.getSelected(), model.getEntries(), model.getQueueEntries());
        StackPane multiR = (StackPane) multi.build();
        pane.setCenter(multiR);
        var sidebarR = sidebar.build();
        pane.setLeft(sidebarR);
        model.getSelected().addListener((c, o, n) -> {
            var wasPrefs = o != null && o.comp() instanceof PrefsPageComp;
            if (wasPrefs) {
                AppPrefs.get().save();
            }
        });
        pane.getStyleClass().add("layout");
        return new Structure(pane, multiR, sidebarR, new ArrayList<>(multiR.getChildren()));
    }

    public record Structure(BorderPane pane, StackPane stack, Region sidebar, List<Node> children)
            implements RegionStructure<BorderPane> {

        public void prepareAddition() {
            stack.getChildren().clear();
            sidebar.setDisable(true);
        }

        public void show() {
            stack.getChildren().add(children.getFirst());
            PlatformThread.runNestedLoopIteration();
            sidebar.setDisable(false);
            stack.requestFocus();

            // Attaching a page builds it. Do that when it gets selected or in the background after startup
            for (int i = 1; i < children.size(); i++) {
                var child = children.get(i);
                child.visibleProperty().subscribe(v -> {
                    if (v) {
                        attach(child);
                    }
                });
            }
            GlobalTimer.delay(() -> Platform.runLater(() -> prebuild(1)), Duration.ofSeconds(3));
        }

        private void prebuild(int index) {
            if (index >= children.size() || stack.getScene() == null) {
                return;
            }

            // Spread the work over separate events, so pulses can run in between
            var node = (Region) children.get(index);
            Runnable next = () -> Platform.runLater(() -> prebuild(index + 1));
            if (!node.isVisible() && attach(node)) {
                Platform.runLater(() -> {
                    prelayout(node);
                    next.run();
                });
            } else {
                next.run();
            }
        }

        private void prelayout(Region r) {
            // Hidden pages are unmanaged, so lay them out once at the actual size
            r.resize(stack.getWidth(), stack.getHeight());
            r.layout();
        }

        private boolean attach(Node node) {
            if (stack.getChildren().contains(node)) {
                return false;
            }

            stack.getChildren().add(node);
            return true;
        }

        @Override
        public BorderPane get() {
            return pane;
        }
    }
}
