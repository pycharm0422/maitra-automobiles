package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.common.Phone;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;

/**
 * Prepares payment links for WhatsApp. The admin presses Send in WhatsApp, because sending without that needs the paid
 * WhatsApp Business API.
 */
@Component
class WhatsAppRequestSender implements RequestSender {
    /** Says that this class handles WhatsApp. */
    @Override
    public Channel channel() {
        return Channel.WHATSAPP;
    }

    /** Makes the address that opens the customer's chat with the message typed in. Calls Phone.local for the ten digits. */
    @Override
    public String send(Booking booking, RequestMessage message) {
        String text = URLEncoder.encode(message.text(), StandardCharsets.UTF_8).replace("+", "%20");
        return "https://wa.me/91" + Phone.local(booking.phone()) + "?text=" + text;
    }
}
