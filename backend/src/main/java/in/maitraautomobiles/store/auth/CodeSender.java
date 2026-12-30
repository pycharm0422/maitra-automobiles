package in.maitraautomobiles.store.auth;

/** One way of getting a login code to a person. Each kind of contact has one. */
interface CodeSender {
    Contact.Kind kind();

    void send(String to, String code);
}
