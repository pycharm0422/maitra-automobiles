package in.maitraautomobiles.store.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class LoginCodeServiceTest {
    private static final Contact EMAIL = new Contact(Contact.Kind.EMAIL, "asha@example.com");
    private final LoginCodeRepository codes = mock(LoginCodeRepository.class);
    private final CodeGenerator generator = mock(CodeGenerator.class);
    private final CodeSender sender = mock(CodeSender.class);
    private LoginCodeService service;

    @BeforeEach
    void emailOnly() {
        when(sender.kind()).thenReturn(Contact.Kind.EMAIL);
        when(generator.next()).thenReturn("123456");
        when(codes.add(any(), any(), any())).thenReturn(5L);
        service = new LoginCodeService(codes, generator, List.of(sender), Samples.settings());
    }

    /** Gives the hash that the service stored for its last code. */
    private String storedHash() {
        var hash = ArgumentCaptor.forClass(String.class);
        verify(codes).add(eq("asha@example.com"), hash.capture(), anyString());
        return hash.getValue();
    }

    @Test
    void aCodeIsSentAndOnlyItsHashIsStored() {
        assertThat(service.send(EMAIL, "1.2.3.4")).isNull();
        verify(sender).send("asha@example.com", "123456");
        assertThat(storedHash()).doesNotContain("123456").hasSize(64);
    }

    @Test
    void onlyTheFixedCodeOfDevelopmentIsShown() {
        when(generator.fixed()).thenReturn(true);
        assertThat(service.send(EMAIL, "1.2.3.4")).isEqualTo("123456");
    }

    @Test
    void askingTooOftenIsRefusedBeforeAnythingIsSent() {
        when(codes.sentTo("asha@example.com", 60)).thenReturn(1L);
        assertThatThrownBy(() -> service.send(EMAIL, "1.2.3.4")).hasMessageContaining("wait a minute");
        when(codes.sentTo("asha@example.com", 60)).thenReturn(0L);
        when(codes.sentTo("asha@example.com", 3600)).thenReturn(5L);
        assertThatThrownBy(() -> service.send(EMAIL, "1.2.3.4")).hasMessageContaining("in an hour");
        when(codes.sentTo("asha@example.com", 3600)).thenReturn(4L);
        when(codes.sentFromIp("1.2.3.4", 3600)).thenReturn(20L);
        assertThatThrownBy(() -> service.send(EMAIL, "1.2.3.4")).hasMessageContaining("in an hour");
        verify(sender, never()).send(any(), any());
    }

    @Test
    void aCodeThatCouldNotBeSentIsDeletedSoThatTheVisitorCanAskAgain() {
        doThrow(new IllegalStateException("mail is down")).when(sender).send(any(), any());
        assertThatThrownBy(() -> service.send(EMAIL, "1.2.3.4")).hasMessageContaining("could not send");
        verify(codes).delete(5L);
    }

    @Test
    void withoutAnSmsCompanyAMobileNumberGetsNoCode() {
        assertThatThrownBy(() -> service.send(new Contact(Contact.Kind.MOBILE, "+919876543210"), "1.2.3.4")).hasMessageContaining("use your email");
    }

    @Test
    void anAdminsCodeHasNoLimits() {
        when(codes.sentTo(anyString(), anyInt())).thenReturn(100L);
        assertThat(service.issue(EMAIL)).isEqualTo("123456");
        verify(codes).add(eq("asha@example.com"), any(), eq("admin"));
    }

    @Test
    void onlyTheRightCodeWorksAndOnlyOnce() {
        service.issue(EMAIL);
        var stored = Optional.of(new LoginCodeRepository.StoredCode(5, storedHash()));
        when(codes.tryNewest("asha@example.com", 5)).thenReturn(stored);
        assertThatThrownBy(() -> service.verify(EMAIL, "654321")).hasMessageContaining("not right");
        verify(codes, never()).markUsed(5);
        when(codes.markUsed(5)).thenReturn(true, false);
        service.verify(EMAIL, "123456");
        assertThatThrownBy(() -> service.verify(EMAIL, "123456")).hasMessageContaining("already been used");
    }

    @Test
    void anExpiredCodeIsExplained() {
        when(codes.tryNewest(anyString(), anyInt())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.verify(EMAIL, "123456")).hasMessageContaining("expired");
    }
}
