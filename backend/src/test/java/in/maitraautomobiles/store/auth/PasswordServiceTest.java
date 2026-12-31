package in.maitraautomobiles.store.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.common.ApiException;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class PasswordServiceTest {
    private static final Contact ASHA = new Contact(Contact.Kind.EMAIL, "asha@example.com");
    private final UserRepository users = mock(UserRepository.class);
    private final PasswordAttemptRepository attempts = mock(PasswordAttemptRepository.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final PasswordService service = new PasswordService(users, attempts, encoder);

    @BeforeEach
    void ashaHasAPassword() {
        when(users.passwordHash(ASHA)).thenReturn(Optional.of(encoder.encode("green mango")));
        when(attempts.add(any(), any())).thenReturn(9L);
        when(attempts.recentFor(ASHA)).thenReturn(1L);
        when(attempts.recentFrom("ip")).thenReturn(1L);
    }

    @Test
    void theLengthIsCheckedInBytesBecauseTheHashReadsOnly72() {
        assertThatThrownBy(() -> service.checkUsable("1234567")).hasMessageContaining("at least 8");
        assertThatCode(() -> service.checkUsable("x".repeat(72))).doesNotThrowAnyException();
        assertThatThrownBy(() -> service.checkUsable("x".repeat(73))).hasMessageContaining("too long");
        assertThatThrownBy(() -> service.checkUsable("अ".repeat(25))).hasMessageContaining("too long");
    }

    @Test
    void onlyAHashIsStored() {
        service.set(7, "green mango");
        var hash = ArgumentCaptor.forClass(String.class);
        verify(users).setPasswordHash(eq(7L), hash.capture());
        assertThat(encoder.matches("green mango", hash.getValue())).isTrue();
        assertThatThrownBy(() -> service.set(7, "short")).isInstanceOf(ApiException.class);
    }

    @Test
    void aRightPasswordForgetsTheWrongTries() {
        service.verify(ASHA, "green mango", "ip");
        verify(attempts).clear(ASHA);
    }

    @Test
    void aWrongPasswordAndAnUnknownAccountGetTheSameAnswer() {
        var nobody = new Contact(Contact.Kind.EMAIL, "nobody@example.com");
        when(users.passwordHash(nobody)).thenReturn(Optional.empty());
        String wrong = org.assertj.core.api.Assertions.catchThrowable(() -> service.verify(ASHA, "red mango", "ip")).getMessage();
        assertThatThrownBy(() -> service.verify(nobody, "no such account", "ip")).hasMessage(wrong);
        verify(attempts, never()).clear(any());
    }

    @Test
    void theSixthTryIsRefusedEvenWithTheRightPassword() {
        when(attempts.recentFor(ASHA)).thenReturn(6L);
        assertThatThrownBy(() -> service.verify(ASHA, "green mango", "ip"))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS));
        verify(attempts).remove(9);
        when(attempts.recentFor(ASHA)).thenReturn(1L);
        when(attempts.recentFrom("ip")).thenReturn(31L);
        assertThatThrownBy(() -> service.verify(ASHA, "green mango", "ip")).hasMessageContaining("Too many");
    }
}
