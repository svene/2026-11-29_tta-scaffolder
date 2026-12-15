package org.acme.shop.cross.devreload;

import org.acme.shop.cross.htmlrender.app.UiEventName;
import org.acme.shop.cross.htmlrender.infra.UiChannelOpened;
import org.acme.shop.cross.htmlrender.infra.UiEventsSSE;
import io.quarkus.arc.profile.IfBuildProfile;
import io.quarkus.runtime.Startup;
import io.quarkus.scheduler.Scheduled;
import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Dev only: polls the browser bundle that {@code npm run watch} (in inbound-http-json-vm) rewrites, and pushes the UI
 * event {@code DevReload} over {@code /ui-events} when it changes, and to every page that opens the channel. Its data is
 * the build id, the bundle's modification time; a page that sees a different id than before reloads (hx-ui-events).
 * Java changes need no help: Quarkus dev mode restarts on the next request.
 */
@IfBuildProfile("dev")
@ApplicationScoped
@Startup
public class JsBundleWatcher {

	private static final Logger LOG = Logger.getLogger(JsBundleWatcher.class);

	/** Relative to the dev-mode working directory, which is app-server. */
	@ConfigProperty(name = "dev-reload.bundle",
		defaultValue = "../inbound-http-json-vm/target/classes/META-INF/resources/js/hono/hx-hono.js")
	String bundle;

	@Inject
	UiEventsSSE uiEventsSSE;

	private volatile long lastModified = -1;

	@Scheduled(every = "1s")
	@RunOnVirtualThread
	void checkBundle() throws IOException {
		if (!Files.exists(Path.of(bundle))) return;
		long current = Files.getLastModifiedTime(Path.of(bundle)).toMillis();
		if (current != lastModified) {
			boolean rebuilt = lastModified != -1;
			lastModified = current;
			if (rebuilt) {
				LOG.info("browser bundle changed: pushing DevReload");
				broadcast();
			}
		}
	}

	/** A page just opened the channel: it learns the build id it is on. */
	void onChannelOpened(@Observes UiChannelOpened event) {
		if (lastModified != -1) broadcast();
	}

	private void broadcast() {
		uiEventsSSE.broadcast(UiEventName.DevReload.name(), String.valueOf(lastModified));
	}
}
