package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.auth.CustomerAccounts;
import in.maitraautomobiles.store.auth.LinkLogin;
import in.maitraautomobiles.store.common.ApiException;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** Sends a customer the link that signs them in and lets them pay. Every message has a new code. */
@Service
class RequestDelivery {
    private final BookingService bookings;
    private final LinkLogin login;
    private final CustomerAccounts customers;
    private final Map<Channel, RequestSender> senders;

    /** Receives its helpers from Spring, and lists every RequestSender by the way that it handles. */
    RequestDelivery(BookingService bookings, LinkLogin login, CustomerAccounts customers, List<RequestSender> senders) {
        this.bookings = bookings;
        this.login = login;
        this.customers = customers;
        this.senders = senders.stream().collect(Collectors.toMap(RequestSender::channel, Function.identity()));
    }

    /**
     * Sends the link of an unpaid request. Calls LinkLogin.newCode for the code, RequestMessage.write for the words, and
     * the RequestSender of the chosen way to send them. Returns what that sender returns.
     */
    String send(Booking b, Channel channel, String storeAddress) {
        if (!b.status().canBePaid()) {
            throw ApiException.conflict("This request is already paid or closed.");
        }
        if (channel.contact(b) == null) {
            throw ApiException.badRequest("This request has no email.");
        }
        customers.checkNotAdmin(b.phone(), b.email());
        String code = login.newCode(channel.contact(b));
        String vehicle = bookings.itemsOf(b).getFirst().vehicleName();
        return senders.get(channel).send(b, RequestMessage.write(b, vehicle, channel, code, storeAddress));
    }
}
