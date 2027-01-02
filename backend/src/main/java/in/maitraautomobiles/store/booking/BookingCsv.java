package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.common.IndiaTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/** Writes bookings as a spreadsheet file. */
@Component
class BookingCsv {
    private static final List<Object> HEADER = List.of("Booking", "Status", "Created", "Paid", "Customer", "Email",
            "Phone", "At store", "Address", "City", "State", "PIN", "Vehicles", "Price", "Online payment", "Balance");

    private final BookingService bookings;

    BookingCsv(BookingService bookings) {
        this.bookings = bookings;
    }

    /** Writes the heading and one line for each booking. Calls row and cell. */
    String write(List<Booking> rows) {
        // The leading mark makes Excel read Hindi and other scripts correctly.
        return "\uFEFF" + Stream.concat(Stream.of(HEADER), rows.stream().map(this::row))
                .map(r -> r.stream().map(BookingCsv::cell).collect(Collectors.joining(",")))
                .collect(Collectors.joining("\r\n"));
    }

    /** Gives the values of one line, in the order of the heading. Calls BookingService.itemsOf, date and text. */
    private List<Object> row(Booking b) {
        String vehicles = bookings.itemsOf(b).stream().map(BookingItem::vehicleName).collect(Collectors.joining("; "));
        return List.of(b.number(), b.status(), date(b.createdAt()), date(b.paidAt()), b.customerName(), text(b.email()),
                b.phone(), b.atStore() ? "Yes" : "No", text(b.address()), text(b.city()), text(b.state()), text(b.pincode()), vehicles, b.priceTotal(), b.depositTotal(),
                b.balance());
    }

    /** Text starting with these signs would run as a formula in Excel, so it gets a leading apostrophe. */
    static String cell(Object value) {
        String s = value.toString();
        if (!(value instanceof Number) && !s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) {
            s = "'" + s;
        }
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    /** Gives an empty text in place of null. */
    private static String text(String s) {
        return s == null ? "" : s;
    }

    /** Writes a time in Indian time, in a form that spreadsheets understand. */
    private static String date(OffsetDateTime t) {
        return t == null ? "" : t.atZoneSameInstant(IndiaTime.ZONE).toLocalDateTime().withNano(0).toString().replace('T', ' ');
    }
}
