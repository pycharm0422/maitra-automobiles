package in.maitraautomobiles.store.mail;

import java.util.Locale;

/** A Gmail address and its app password, which is not the password that a person logs in to Gmail with. */
record GmailAccount(String address, String appPassword) {
    GmailAccount {
        address = address.strip().toLowerCase(Locale.ROOT);
        // Google shows the password in four groups, and people copy the spaces too.
        appPassword = appPassword.replaceAll("\\s", "");
    }

    /** Says whether both the address and the password are there. */
    boolean complete() {
        return !address.isEmpty() && !appPassword.isEmpty();
    }

    /** Keeps the password out of logs. */
    @Override
    public String toString() {
        return "GmailAccount[" + address + "]";
    }
}
