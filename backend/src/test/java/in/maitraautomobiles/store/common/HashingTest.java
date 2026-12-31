package in.maitraautomobiles.store.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HashingTest {
    @Test
    void theSignatureIsTheOneInTheStandard() {
        // Test case 2 of RFC 4231.
        assertThat(Hashing.hmacSha256("Jefe", "what do ya want for nothing?"))
                .isEqualTo("5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843");
    }

    @Test
    void onlyTheSameTextMatches() {
        assertThat(Hashing.matches("abc", "abc")).isTrue();
        assertThat(Hashing.matches("abc", "abd")).isFalse();
        assertThat(Hashing.matches("abc", "ab")).isFalse();
        assertThat(Hashing.matches("abc", null)).isFalse();
    }
}
