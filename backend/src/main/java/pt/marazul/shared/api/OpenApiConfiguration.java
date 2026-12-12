package pt.marazul.shared.api;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.ArrayList;
import java.util.List;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {
    public static final String STAFF_SESSION = "staffSession";
    public static final String GUEST_BEARER = "guestBearer";
    public static final String CSRF_TOKEN = "csrfToken";
    public static final String STAFF_COOKIE = "marazul_session";
    static final String CSRF_HEADER = "X-XSRF-TOKEN";

    static final String DESCRIPTION = """
            API do MarAzul: reserva, desbloqueio e devolução de bicicletas elétricas de hotel, com a gestão da frota, \
            da rede, do contrato e da manutenção. Este documento é a referência para quem programa contra a API.

            ## Quem chama
            | Quem | Como se autentica | Onde |
            | :- | :- | :- |
            | Hóspede | `POST /api/auth/guest` com o código pessoal devolve um token; enviar `Authorization: Bearer <token>` | `/api/bookings`, `/api/trips`, `/api/charges`, `/api/guests`, pesquisa |
            | Equipa (administradora, coordenação, técnicos, gestora do cliente) | `POST /api/auth/login` põe o cookie `marazul_session` (HttpOnly) | `/api/vehicles`, `/api/tickets`, `/api/contract`, `/api/metrics`, … |
            | Qualquer pessoa | Sem sessão | `/gbfs/v3/*`, `/actuator/health`, esta documentação |

            Cada operação indica na secção de segurança com que sessão se chama e, na descrição, que papéis podem. No Swagger, \
            carregue em **Authorize**: o hóspede cola o token; a equipa entra primeiro na aplicação (o cookie vai sozinho); \
            e quem chama POST, PUT, PATCH ou DELETE cola também o token CSRF.

            ## Pedidos que alteram dados
            Todos os POST, PUT, PATCH e DELETE precisam do cabeçalho CSRF. Obtenha-o com `GET /api/auth/csrf`, que devolve \
            o nome do cabeçalho e o valor, e envie-o em cada pedido. Sem ele a resposta é 403.

            ## Convenções
            - **Dinheiro**: sempre inteiros em cêntimos (`depositCents`, `chargeCents`); nunca decimais.
            - **Instantes**: ISO-8601 em UTC. A hora de Lisboa só aparece em `returnDeadline` (HH:mm) e nas mensagens ao utilizador.
            - **Identificadores**: UUID para entidades; os hubs, pontos de interesse e bicicletas usam o código (`hotel-alvina-mar`, `B-17`).
            - **Valores do contrato** (preços, caução, bateria mínima, prazos, idades): vêm da versão em vigor em `GET /api/contract` \
            e nunca estão fixos no código. Uma reserva guarda a versão com que foi feita.

            ## Erros
            Todos os erros são Problem Details (RFC 9457) com `type`, `title`, `status`, `detail` e `instance`. Uma regra de \
            negócio violada acrescenta `rule`:
            | Estado | Quando | `rule` |
            | :- | :- | :- |
            | 400 | Pedido mal formado ou campo obrigatório em falta | — |
            | 401 | Sem sessão válida | — |
            | 403 | Papel sem permissão, falta o cabeçalho CSRF, ou o recurso é de outro hóspede (por exemplo, o histórico de viagens ou de encargos de outro hóspede) | — |
            | 404 | Entidade inexistente (ou de outro hóspede) | — |
            | 409 | Conflito com o estado atual (reserva sobreposta, código repetido, estado mudou) | `BR7`, `BR10`, `VEHICLE_CODE`, `TICKET_ALREADY_OPEN`, … |
            | 422 | Regra de negócio violada | `BR1` a `BR16`, ou um código como `VEHICLE_LIFECYCLE` |
            | 429 | Demasiadas tentativas de entrada do hóspede; ver `Retry-After` | — |

            As regras `BR1` a `BR16` são as da especificação; o manual de utilização explica cada uma em linguagem de quem usa a aplicação.
            """;

    @Bean
    OpenAPI marAzulOpenApi() {
        return new OpenAPI()
                .info(new Info().title("MarAzul · API").version("1.0").description(DESCRIPTION))
                .components(new Components()
                        .addSecuritySchemes(STAFF_SESSION, new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.COOKIE)
                                .name(STAFF_COOKIE)
                                .description("Cookie de sessão da equipa, posto por `POST /api/auth/login` (8 horas, HttpOnly, "
                                        + "SameSite=Strict). O navegador envia-o sozinho; o Swagger só funciona com ele "
                                        + "depois de entrar na aplicação no mesmo endereço."))
                        .addSecuritySchemes(GUEST_BEARER, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .description("Token do hóspede devolvido por `POST /api/auth/guest`. Cole só o token no "
                                        + "botão Authorize; o Swagger acrescenta `Bearer`."))
                        .addSecuritySchemes(CSRF_TOKEN, new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name(CSRF_HEADER)
                                .description("Valor `token` devolvido por `GET /api/auth/csrf`. Obrigatório em todos os "
                                        + "pedidos POST, PUT, PATCH e DELETE, da equipa e do hóspede; sem ele a resposta é 403.")));
    }

    @Bean
    GlobalOpenApiCustomizer csrfOnEveryChangingOperation() {
        return openApi -> openApi.getPaths().values().forEach(item -> item.readOperationsMap().forEach((method, operation) -> {
            if (method == PathItem.HttpMethod.GET || method == PathItem.HttpMethod.HEAD
                    || method == PathItem.HttpMethod.OPTIONS) {
                return;
            }
            List<SecurityRequirement> requirements = new ArrayList<>();
            if (operation.getSecurity() == null || operation.getSecurity().isEmpty()) {
                requirements.add(new SecurityRequirement().addList(CSRF_TOKEN));
            } else {
                operation.getSecurity().forEach(requirement -> {
                    SecurityRequirement withCsrf = new SecurityRequirement();
                    withCsrf.putAll(requirement);
                    withCsrf.addList(CSRF_TOKEN);
                    requirements.add(withCsrf);
                });
            }
            operation.setSecurity(requirements);
        }));
    }
}
