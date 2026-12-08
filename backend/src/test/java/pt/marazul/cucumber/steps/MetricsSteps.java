package pt.marazul.cucumber.steps;

import io.cucumber.java.After;
import io.cucumber.java.pt.Dado;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.metrics.domain.Histogram;
import pt.marazul.metrics.domain.MetricsWindow;
import pt.marazul.metrics.domain.MinuteSample;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

public class MetricsSteps {
    // Cada cenário recebe um instante 2 dias à frente do anterior, para a janela de 24 h partilhada
    // (e o amostrador de 60 s) não contaminarem os valores exatos.
    private static final AtomicLong SCENARIOS = new AtomicLong();

    private final MutableClock clock;
    private final MetricsWindow window;
    private final ApiSteps api;
    private final StaffAccountService accounts;
    private Instant originalInstant;

    public MetricsSteps(MutableClock clock, MetricsWindow window, ApiSteps api, StaffAccountService accounts) {
        this.accounts = accounts;
        this.clock = clock;
        this.window = window;
        this.api = api;
    }

    @Dado("as métricas do último dia com {int} respostas de {string}, das quais {int} com erro 5xx")
    public void respostas(int requests, String prefix, int serverErrors) {
        add(1, requests, serverErrors, Histogram.empty(), Histogram.empty());
    }

    @Dado("latências das respostas com p95 de {int} milissegundos")
    public void latencias(int millis) {
        add(2, 0, 0, exact(millis / 1000.0), Histogram.empty());
    }

    @Dado("um atraso de telemetria de {int} segundos")
    public void atraso(int seconds) {
        add(3, 0, 0, Histogram.empty(), exact(seconds));
    }

    @Dado("não estou autenticado")
    public void naoAutenticado() {
        api.terminarSessao();
        api.autenticarComoHospede(null);
    }

    // AuthSteps guarda a sessão só para quem a lê dele; o «consulto» do ApiSteps usa a sua, por isso entra-se pelo ApiSteps.
    @Dado("tenho sessão como gestora do cliente")
    public void sessaoGestora() {
        login(StaffRole.CLIENT_MANAGER);
    }

    @Dado("tenho sessão como técnico")
    public void sessaoTecnico() {
        login(StaffRole.TECHNICIAN);
    }

    private void login(StaffRole role) {
        String email = role.name().toLowerCase() + "-" + UUID.randomUUID() + "@marazul.test";
        accounts.create(email, "Rui Sampaio", "uma-palavra-passe-segura", role);
        api.autenticar(email, "uma-palavra-passe-segura");
    }

    @After
    public void restoreClock() {
        if (originalInstant != null) {
            clock.set(originalInstant);
        }
    }

    private static Histogram exact(double upperBoundSeconds) {
        return Histogram.of(Map.of(upperBoundSeconds, 100L), 100);
    }

    private void add(int minutesAgo, long requests, long serverErrors, Histogram latency, Histogram delay) {
        if (originalInstant == null) {
            originalInstant = clock.instant();
            clock.set(Instant.now().plus(Duration.ofDays(2 * (SCENARIOS.incrementAndGet() + 1))));
        }
        window.add(new MinuteSample(clock.instant().minus(Duration.ofMinutes(minutesAgo)), requests, serverErrors,
                latency, delay));
    }
}
