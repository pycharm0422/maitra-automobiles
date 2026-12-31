package in.maitraautomobiles.store.common;

import static org.assertj.core.api.Assertions.assertThat;

import in.maitraautomobiles.store.Samples;
import org.junit.jupiter.api.Test;

class SecretBoxTest {
    private final SecretBox box = new SecretBox(Samples.settings());

    @Test
    void aLockedTextOpensAgainAndLooksDifferentEachTime() {
        String locked = box.lock("पासवर्ड ₹");
        assertThat(box.open(locked)).contains("पासवर्ड ₹");
        assertThat(locked).doesNotContain("पासवर्ड").isNotEqualTo(box.lock("पासवर्ड ₹"));
    }

    @Test
    void anotherSecretOrAChangedTextOpensNothing() {
        var other = new Samples.Settings();
        other.secret = "another-secret-another-secret-another-1";
        String locked = box.lock("password");
        assertThat(new SecretBox(other.build()).open(locked)).isEmpty();
        char last = locked.charAt(20) == 'A' ? 'B' : 'A';
        assertThat(box.open(locked.substring(0, 20) + last + locked.substring(21))).isEmpty();
        assertThat(box.open("not locked")).isEmpty();
        assertThat(box.open("")).isEmpty();
    }
}
