package in.maitraautomobiles.store.auth;

import in.maitraautomobiles.store.mail.EmailSender;
import org.springframework.stereotype.Component;

@Component
class EmailCodeSender implements CodeSender {
    private final EmailSender email;

    EmailCodeSender(EmailSender email) {
        this.email = email;
    }

    /** Says that this class reaches emails. */
    @Override
    public Contact.Kind kind() {
        return Contact.Kind.EMAIL;
    }

    /** Emails the code with a short text. Calls EmailSender.send. */
    @Override
    public void send(String to, String code) {
        email.send(to, code + " is your Maitra Automobiles login code",
                "Your login code is " + code + ".\n\nIt works for 10 minutes. If you did not ask for it, "
                        + "you can ignore this email.");
    }
}
