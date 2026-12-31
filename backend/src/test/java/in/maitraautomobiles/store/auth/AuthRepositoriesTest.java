package in.maitraautomobiles.store.auth;

import static org.assertj.core.api.Assertions.assertThat;

import in.maitraautomobiles.store.DatabaseTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** UserRepository, LoginCodeRepository and PasswordAttemptRepository against a real PostgreSQL. */
class AuthRepositoriesTest extends DatabaseTest {
    private static final Contact EMAIL = new Contact(Contact.Kind.EMAIL, "asha@example.com");
    private static final Contact MOBILE = new Contact(Contact.Kind.MOBILE, "+919876543210");
    @Autowired UserRepository users;
    @Autowired LoginCodeRepository codes;
    @Autowired PasswordAttemptRepository attempts;

    @Test
    void savingAContactTwiceGivesTheSameAccountAndKeepsItsName() {
        AppUser first = users.save(EMAIL, null);
        assertThat(users.isFirstLogin(first.id())).isTrue();
        assertThat(users.save(EMAIL, "Asha").name()).isEqualTo("Asha");
        assertThat(users.save(EMAIL, "Someone else")).isEqualTo(new AppUser(first.id(), "asha@example.com", null, "Asha", "CUSTOMER"));
        assertThat(users.save(MOBILE, null).id()).isNotEqualTo(first.id());
    }

    @Test
    void aSecondLoginIsNoLongerTheFirst() {
        long id = users.save(EMAIL, null).id();
        change("update users set created_at = created_at - interval '1 day', last_login_at = last_login_at - interval '1 day'");
        users.save(EMAIL, null);
        assertThat(users.isFirstLogin(id)).isFalse();
    }

    @Test
    void theNumberComesBeforeTheEmail() {
        long byEmail = addUser("asha@example.com", null);
        long byPhone = addUser(null, "+919876543210");
        assertThat(users.findId("+919876543210", "asha@example.com")).contains(byPhone);
        assertThat(users.findId("+919811111111", "asha@example.com")).contains(byEmail);
        assertThat(users.findId("+919811111111", null)).isEmpty();
        users.addIfNew("Copy", "+919876543210", "new@example.com");
        assertThat(number("select count(*) from users")).isEqualTo(2);
        assertThat(users.findByPhone("+919876543210")).get().extracting(AppUser::id).isEqualTo(byPhone);
    }

    @Test
    void rolesNamesAndPasswordsAreStored() {
        long id = users.save(EMAIL, null).id();
        assertThat(users.isAdmin(id)).isFalse();
        assertThat(users.isAdmin(999)).isFalse();
        assertThat(users.hasPassword(id)).isFalse();
        assertThat(users.passwordHash(EMAIL)).isEmpty();
        users.setRole(id, "ADMIN");
        users.setName(id, "Asha K");
        users.setPasswordHash(id, "HASH");
        assertThat(users.isAdmin(id)).isTrue();
        assertThat(users.get(id).name()).isEqualTo("Asha K");
        assertThat(users.hasPassword(id)).isTrue();
        assertThat(users.passwordHash(EMAIL)).contains("HASH");
        assertThat(users.passwordHash(MOBILE)).isEmpty();
        assertThat(users.setContact(id, MOBILE)).isTrue();
        assertThat(users.get(id).phone()).isEqualTo("+919876543210");
    }

    @Test
    void aContactOfAnotherAccountIsNotTaken() {
        addUser(null, "+919876543210");
        long id = addUser("asha@example.com", null);
        assertThat(users.setContact(id, MOBILE)).isFalse();
    }

    @Test
    void onlyTheNewestUnusedCodeWorksForFiveTries() {
        long old = codes.add("asha@example.com", "OLD", "ip");
        long id = codes.add("asha@example.com", "NEW", "ip");
        for (int i = 0; i < 5; i++) {
            assertThat(codes.tryNewest("asha@example.com", 5)).contains(new LoginCodeRepository.StoredCode(id, "NEW"));
        }
        assertThat(codes.tryNewest("asha@example.com", 5)).isEmpty();
        assertThat(codes.tryNewest("other@example.com", 5)).isEmpty();
        assertThat(old).isLessThan(id);
    }

    @Test
    void aUsedOrExpiredCodeDoesNotFallBackToAnOlderOne() {
        codes.add("asha@example.com", "OLD", "ip");
        long id = codes.add("asha@example.com", "NEW", "ip");
        assertThat(codes.markUsed(id)).isTrue();
        assertThat(codes.markUsed(id)).isFalse();
        assertThat(codes.tryNewest("asha@example.com", 5)).isEmpty();
        change("update login_codes set used_at = null, expires_at = now() - interval '1 second' where id = " + id);
        assertThat(codes.tryNewest("asha@example.com", 5)).isEmpty();
    }

    @Test
    void codesAreCountedForAContactAndAnAddressAndOldOnesAreDeleted() {
        long id = codes.add("asha@example.com", "A", "1.1.1.1");
        codes.add("asha@example.com", "B", "2.2.2.2");
        change("update login_codes set created_at = now() - interval '2 minutes' where id = " + id);
        assertThat(codes.sentTo("asha@example.com", 60)).isEqualTo(1);
        assertThat(codes.sentTo("asha@example.com", 3600)).isEqualTo(2);
        assertThat(codes.sentFromIp("1.1.1.1", 3600)).isEqualTo(1);
        change("update login_codes set created_at = now() - interval '2 days' where id = " + id);
        codes.deleteOld();
        assertThat(number("select count(*) from login_codes")).isEqualTo(1);
        codes.delete(number("select id from login_codes"));
        assertThat(number("select count(*) from login_codes")).isZero();
    }

    @Test
    void wrongPasswordsCountForFifteenMinutes() {
        long first = attempts.add(EMAIL, "ip");
        attempts.add(EMAIL, "ip");
        attempts.add(MOBILE, "ip");
        assertThat(attempts.recentFor(EMAIL)).isEqualTo(2);
        assertThat(attempts.recentFrom("ip")).isEqualTo(3);
        change("update password_attempts set created_at = now() - interval '16 minutes' where id = " + first);
        assertThat(attempts.recentFor(EMAIL)).isEqualTo(1);
        attempts.clear(EMAIL);
        assertThat(attempts.recentFrom("ip")).isEqualTo(1);
        attempts.remove(number("select max(id) from password_attempts"));
        assertThat(attempts.recentFrom("ip")).isZero();
    }
}
