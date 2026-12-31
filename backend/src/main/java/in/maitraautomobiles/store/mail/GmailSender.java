package in.maitraautomobiles.store.mail;

import in.maitraautomobiles.store.common.AppProperties;
import java.net.URI;
import java.util.Properties;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;

/** Sends email through Gmail's own mail server, from any Gmail account that has an app password. */
@Component
class GmailSender {
    private static final String TIMEOUT = "10000";

    private final URI server;
    private final String senderName;

    GmailSender(AppProperties props) {
        this.server = URI.create(props.mail().gmailServer());
        this.senderName = props.business().name();
    }

    /** Sends one email from this account, through Spring's mail client. */
    void send(GmailAccount from, String to, String subject, String text) {
        String protocol = server.getScheme();
        var gmail = new JavaMailSenderImpl();
        gmail.setProtocol(protocol);
        gmail.setHost(server.getHost());
        gmail.setPort(server.getPort());
        gmail.setUsername(from.address());
        gmail.setPassword(from.appPassword());
        gmail.setDefaultEncoding("UTF-8");
        Properties p = gmail.getJavaMailProperties();
        p.put("mail." + protocol + ".auth", "true");
        p.put("mail." + protocol + ".ssl.checkserveridentity", "true");
        for (String limit : new String[] {"connectiontimeout", "timeout", "writetimeout"}) {
            p.put("mail." + protocol + "." + limit, TIMEOUT);
        }

        var message = new SimpleMailMessage();
        message.setFrom(senderName + " <" + from.address() + ">");
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        gmail.send(message);
    }
}
