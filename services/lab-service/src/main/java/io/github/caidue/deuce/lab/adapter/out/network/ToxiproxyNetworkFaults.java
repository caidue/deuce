package io.github.caidue.deuce.lab.adapter.out.network;

import eu.rekawek.toxiproxy.Proxy;
import eu.rekawek.toxiproxy.ToxiproxyClient;
import eu.rekawek.toxiproxy.model.Toxic;
import eu.rekawek.toxiproxy.model.ToxicDirection;
import io.github.caidue.deuce.lab.application.command.port.NetworkFaults;
import io.github.caidue.deuce.lab.domain.Fault;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

/**
 * Network faults through the Toxiproxy API. The proxies themselves are configuration
 * (infra/compose/toxiproxy/toxiproxy.json); the lab only adds toxics and switches proxies off and on.
 */
@ApplicationScoped
class ToxiproxyNetworkFaults implements NetworkFaults {

    private static final Logger LOG = Logger.getLogger(ToxiproxyNetworkFaults.class);

    private final ToxiproxyClient toxiproxy;
    private final ScheduledExecutorService restorer = Executors.newSingleThreadScheduledExecutor();
    /** Restores still to come. Cancelled when faults are cleared: a late restore once reopened the next run's cut. */
    private final List<ScheduledFuture<?>> pendingRestores = new CopyOnWriteArrayList<>();

    ToxiproxyNetworkFaults(@ConfigProperty(name = "deuce.lab.toxiproxy.host") String host,
                           @ConfigProperty(name = "deuce.lab.toxiproxy.port") int port) {
        this.toxiproxy = new ToxiproxyClient(host, port);
    }

    @Override
    public void apply(Fault fault, Runnable whenRestored) {
        try {
            Proxy proxy = toxiproxy.getProxy(fault.link());
            switch (fault.kind()) {
                case LATENCY -> {
                    proxy.toxics().latency("lab-latency-down", ToxicDirection.DOWNSTREAM, fault.millis());
                    proxy.toxics().latency("lab-latency-up", ToxicDirection.UPSTREAM, fault.millis());
                }
                case CUT -> {
                    proxy.disable();
                    pendingRestores.add(restorer.schedule(() -> restore(proxy, fault, whenRestored), fault.millis(),
                            TimeUnit.MILLISECONDS));
                }
                case RAIN -> throw new IllegalArgumentException("Rain is not a network fault");
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Toxiproxy refused " + fault, e);
        }
    }

    private static void restore(Proxy proxy, Fault fault, Runnable whenRestored) {
        try {
            proxy.enable();
            whenRestored.run();
        } catch (IOException e) {
            LOG.warnf("Could not restore %s: %s", fault.link(), e.getMessage());
        }
    }

    @Override
    public void clear() {
        pendingRestores.forEach(restore -> restore.cancel(false));
        pendingRestores.clear();
        try {
            for (Proxy proxy : toxiproxy.getProxies()) {
                for (Toxic toxic : proxy.toxics().getAll()) {
                    toxic.remove();
                }
                proxy.enable();
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Toxiproxy refused to clear the faults", e);
        }
    }

    @PreDestroy
    void close() {
        restorer.shutdownNow();
    }
}
