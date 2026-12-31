package in.maitraautomobiles.store.auth;

/** One way of getting a login code to a person. Each kind of contact has one. */
interface CodeSender {
    /** Says which kind of contact this class can reach. */
    Contact.Kind kind();

    /** Sends the code. Throws when it could not be sent. */
    void send(String to, String code);
}
