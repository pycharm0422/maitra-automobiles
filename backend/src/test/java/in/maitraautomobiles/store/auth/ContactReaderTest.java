package in.maitraautomobiles.store.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ContactReaderTest {
    private final AdminPhone adminPhone = mock(AdminPhone.class);
    private final ContactReader reader = new ContactReader(adminPhone);

    @BeforeEach
    void noAlias() {
        when(adminPhone.withoutAlias(anyString())).thenAnswer(x -> x.getArgument(0));
    }

    @Test
    void emailsAndNumbersAreWrittenOneWay() {
        assertThat(reader.read(" Asha.K+x@Example.CO.in ")).isEqualTo(new Contact(Contact.Kind.EMAIL, "asha.k+x@example.co.in"));
        assertThat(reader.read("098765 43210")).isEqualTo(new Contact(Contact.Kind.MOBILE, "+919876543210"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"asha@", "@example.com", "asha@example", "a b@example.com", "asha@example.com, b@example.com", "asha@example.com\nBcc: x@y.com"})
    void brokenEmailsAreRefused(String typed) {
        assertThatThrownBy(() -> reader.read(typed)).hasMessage("Enter a valid email.");
    }

    @Test
    void theMessageSaysWhatIsWrong() {
        assertThatThrownBy(() -> reader.read("12345")).hasMessageContaining("10-digit Indian mobile number");
        assertThatThrownBy(() -> reader.read("asha")).hasMessage("Enter a valid email or mobile number.");
        assertThatThrownBy(() -> reader.read(null)).hasMessage("Enter a valid email or mobile number.");
    }

    @Test
    void theMadeUpAdminNumberIsTheOnlyOneAllowed() {
        when(adminPhone.allows("+91111111111")).thenReturn(true);
        assertThat(reader.read("111111111").value()).isEqualTo("+91111111111");
        assertThatThrownBy(() -> reader.read("222222222")).hasMessageContaining("10-digit");
    }
}
