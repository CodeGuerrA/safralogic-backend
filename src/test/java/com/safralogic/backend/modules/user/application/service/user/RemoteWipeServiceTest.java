package com.safralogic.backend.modules.user.application.service.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.safralogic.backend.modules.user.application.exception.UserNotFoundException;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.persistence.RemoteWipePort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserExistencePort;

class RemoteWipeServiceTest {

    private final UserExistencePort users = mock(UserExistencePort.class);
    private final RemoteWipePort wipes = mock(RemoteWipePort.class);
    private final IdentityProviderPort identity = mock(IdentityProviderPort.class);
    private RemoteWipeService service;

    @BeforeEach
    void setUp() {
        service = new RemoteWipeService(users, wipes, identity);
    }

    /** JWT sem assinatura válida: só o payload importa para a leitura defensiva. */
    private static String token(String payloadJson) {
        Base64.Encoder enc = Base64.getUrlEncoder().withoutPadding();
        return enc.encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8)) + "."
                + enc.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8)) + ".sig";
    }

    private static String tokenOf(String sub, long iat) {
        return token("{\"sub\":\"" + sub + "\",\"iat\":" + iat + ",\"typ\":\"Refresh\"}");
    }

    // ---------- pedido ----------

    @Test
    void recordsTheRequestBeforeRevokingTheSessions() {
        when(users.existsByKeycloakId("kc-1")).thenReturn(true);
        when(identity.endAllSessions("kc-1")).thenReturn(true);

        RemoteWipeService.Result result = service.request("kc-1");

        InOrder order = inOrder(wipes, identity);
        order.verify(wipes).request("kc-1", result.requestedAt());
        order.verify(identity).endAllSessions("kc-1");
        assertThat(result.sessionsRevoked()).isTrue();
    }

    @Test
    void aFailureToRevokeIsReportedToTheOwner_andDoesNotLoseTheRequest() {
        when(users.existsByKeycloakId("kc-1")).thenReturn(true);
        when(identity.endAllSessions("kc-1")).thenReturn(false);

        RemoteWipeService.Result result = service.request("kc-1");

        assertThat(result.sessionsRevoked()).isFalse();
        verify(wipes).request("kc-1", result.requestedAt());
    }

    @Test
    void anUnknownUserRecordsNothingAndRevokesNothing() {
        when(users.existsByKeycloakId("kc-x")).thenReturn(false);

        assertThatThrownBy(() -> service.request("kc-x")).isInstanceOf(UserNotFoundException.class);

        verify(wipes, never()).request(any(), any());
        verify(identity, never()).endAllSessions(any());
    }

    @Test
    void askingAgainIsSafe_andRenewsTheDate() {
        when(users.existsByKeycloakId("kc-1")).thenReturn(true);

        service.request("kc-1");
        service.request("kc-1");

        verify(wipes, org.mockito.Mockito.times(2)).request(org.mockito.ArgumentMatchers.eq("kc-1"), any());
    }

    // ---------- bloqueio do refresh ----------

    @Test
    void aTokenIssuedBeforeTheRequestIsBlocked() {
        when(wipes.latestRequest("kc-1")).thenReturn(Optional.of(Instant.ofEpochSecond(2_000)));

        assertThat(service.blocksRefresh(tokenOf("kc-1", 1_000))).isTrue();
    }

    @Test
    void aTokenIssuedAfterTheRequestPasses_aNewLoginAfterTheWipeWorks() {
        when(wipes.latestRequest("kc-1")).thenReturn(Optional.of(Instant.ofEpochSecond(2_000)));

        assertThat(service.blocksRefresh(tokenOf("kc-1", 2_001))).isFalse();
        assertThat(service.blocksRefresh(tokenOf("kc-1", 2_000))).isFalse(); // mesmo segundo: tolerância de 1 s
    }

    /** O Keycloak ignora pontos no fim do token: ler diferente dele pularia o bloqueio. */
    @Test
    void trailingDotsDoNotEscapeTheBlock() {
        when(wipes.latestRequest("kc-1")).thenReturn(Optional.of(Instant.ofEpochSecond(2_000)));

        assertThat(service.blocksRefresh(tokenOf("kc-1", 1_000) + ".")).isTrue();
        assertThat(service.blocksRefresh(tokenOf("kc-1", 1_000) + "...")).isTrue();
    }

    @Test
    void anAccountWithoutRequestIsNeverAffected() {
        when(wipes.latestRequest("kc-2")).thenReturn(Optional.empty());

        assertThat(service.blocksRefresh(tokenOf("kc-2", 1))).isFalse();
    }

    @Test
    void aRequestOfAnotherUserDoesNotBlockThisOne() {
        when(wipes.latestRequest("kc-bruno")).thenReturn(Optional.empty());
        when(wipes.latestRequest("kc-ana")).thenReturn(Optional.of(Instant.ofEpochSecond(9_999)));

        assertThat(service.blocksRefresh(tokenOf("kc-bruno", 1_000))).isFalse();
    }

    @Test
    void malformedTokensFollowTheCurrentFlow_withoutTouchingTheDatabase() {
        String[] bad = { null, "", "lixo", "a.b", "a.b.c.d", "a.%%%.c", token("not json"), token("[]"),
                token("{\"iat\":1000}"), token("{\"sub\":\"kc-1\"}"), token("{\"sub\":123,\"iat\":1}"),
                token("{\"sub\":\"kc-1\",\"iat\":\"1000\"}"), token("{\"sub\":\"kc-1\",\"iat\":1.5}"),
                "x".repeat(20_000) };

        for (String t : bad) {
            assertThat(service.blocksRefresh(t)).as("token %s", t == null ? "null" : t.length()).isFalse();
        }
        verifyNoInteractions(wipes);
    }
}
