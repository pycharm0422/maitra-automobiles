package in.maitraautomobiles.store.mail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class GmailAccountTest {
    @Test
    void whatPeopleCopyIsTidiedAndThePasswordStaysOutOfLogs() {
        var account = new GmailAccount(" Store@Gmail.com ", "abcd efgh\tijkl mnop");
        assertThat(account.address()).isEqualTo("store@gmail.com");
        assertThat(account.appPassword()).isEqualTo("abcdefghijklmnop");
        assertThat(account.toString()).contains("store@gmail.com").doesNotContain("abcd");
    }

    @Test
    void bothPartsAreNeeded() {
        assertThat(new GmailAccount("a@gmail.com", "x").complete()).isTrue();
        assertThat(new GmailAccount("a@gmail.com", " ").complete()).isFalse();
        assertThat(new GmailAccount(" ", "x").complete()).isFalse();
    }
}
