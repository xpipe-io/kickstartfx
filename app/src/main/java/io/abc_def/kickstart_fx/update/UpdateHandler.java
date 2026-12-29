package io.abc_def.kickstart_fx.update;

import io.abc_def.kickstart_fx.comp.base.ModalButton;
import io.abc_def.kickstart_fx.core.AppProperties;
import io.abc_def.kickstart_fx.issue.ErrorEventFactory;
import io.abc_def.kickstart_fx.issue.TrackEvent;
import io.abc_def.kickstart_fx.platform.GlobalBooleanProperty;
import io.abc_def.kickstart_fx.platform.GlobalObjectProperty;
import io.abc_def.kickstart_fx.prefs.AppPrefs;
import io.abc_def.kickstart_fx.util.BooleanScope;
import io.abc_def.kickstart_fx.util.ThreadHelper;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.Property;

import lombok.Builder;
import lombok.Getter;
import lombok.Value;
import lombok.With;
import lombok.extern.jackson.Jacksonized;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@SuppressWarnings("InfiniteLoopStatement")
@Getter
public abstract class UpdateHandler {

    // These are changed by background threads while the UI adds and removes listeners
    protected final Property<AvailableRelease> lastUpdateCheckResult = new GlobalObjectProperty<>();
    protected final BooleanProperty busy = new GlobalBooleanProperty();

    protected UpdateHandler(boolean startBackgroundThread) {
        if (startBackgroundThread && !AppProperties.get().isUnattendedRun()) {
            startBackgroundUpdater();
        }
    }

    private void startBackgroundUpdater() {
        ThreadHelper.createPlatformThread("updater", true, () -> {
                    ThreadHelper.sleep(Duration.ofMinutes(1).toMillis());
                    event("Starting background updater thread");
                    while (true) {
                        if (AppPrefs.get() != null
                                && AppPrefs.get().automaticallyUpdate().get()) {
                            event("Performing background update");
                            refreshUpdateCheckSilent();
                        }

                        ThreadHelper.sleep(Duration.ofHours(1).toMillis());
                    }
                })
                .start();
    }

    protected void event(String msg) {
        TrackEvent.builder().type("info").message(msg).handle();
    }

    public final AvailableRelease refreshUpdateCheckSilent() {
        try {
            return refreshUpdateCheck();
        } catch (Exception ex) {
            ErrorEventFactory.fromThrowable(ex).discard().handle();
            return null;
        }
    }

    public abstract List<ModalButton> createActions();

    public final AvailableRelease refreshUpdateCheck() throws Exception {
        BooleanScope busyScope;
        synchronized (this) {
            if (busy.getValue()) {
                return lastUpdateCheckResult.getValue();
            }

            busyScope = new BooleanScope(busy).start();
        }

        try (var ignored = busyScope) {
            return refreshUpdateCheckImpl();
        }
    }

    public abstract AvailableRelease refreshUpdateCheckImpl() throws Exception;

    @Value
    @Builder
    @Jacksonized
    @With
    public static class AvailableRelease {
        String sourceVersion;
        String sourceDist;
        String version;
        String releaseUrl;
        String repository;
        String body;
        Instant checkTime;
    }
}
