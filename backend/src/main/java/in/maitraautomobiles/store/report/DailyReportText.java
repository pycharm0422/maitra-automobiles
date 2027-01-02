package in.maitraautomobiles.store.report;

import in.maitraautomobiles.store.common.IndiaTime;
import in.maitraautomobiles.store.common.Rupees;
import in.maitraautomobiles.store.report.DailyReportRepository.Pending;
import in.maitraautomobiles.store.report.DailyReportRepository.Sale;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** The words of the daily report. */
record DailyReportText(String subject, String text) {
    /** A longer list would hide the rest of the email. The dashboard has them all. */
    static final int MOST = 100;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH);

    /** Writes the report for the time since the last one. Calls in, count, list, sale and enquiry. */
    static DailyReportText write(List<Sale> sales, List<Pending> enquiries, OffsetDateTime since, OffsetDateTime now, String storeAddress) {
        String subject = "Daily report, " + in(DAY, now) + ": " + count(sales.size(), "vehicle") + " bought, "
                + count(enquiries.size(), "enquiry") + " pending";
        String text = "Hello,\n\nVehicles bought since " + in(TIME, since) + ": " + sales.size() + list(sales, DailyReportText::sale)
                + "\n\nEnquiries pending: " + enquiries.size() + list(enquiries, DailyReportText::enquiry)
                + "\n\nBookings: " + storeAddress + "/admin/bookings\nEnquiries: " + storeAddress + "/admin/enquiries"
                + "\n\nAn enquiry is pending until you mark it as contacted or closed in the dashboard.";
        return new DailyReportText(subject, text);
    }

    /** Writes a time the Indian way, in Indian time. */
    private static String in(DateTimeFormatter format, OffsetDateTime time) {
        return format.format(time.atZoneSameInstant(IndiaTime.ZONE));
    }

    /** Writes a number with its word, such as "1 enquiry" or "2 enquiries". */
    private static String count(int n, String word) {
        return n + " " + (n == 1 ? word : word.endsWith("y") ? word.substring(0, word.length() - 1) + "ies" : word + "s");
    }

    /** Numbers the entries, and says how many were left out. */
    private static <T> String list(List<T> entries, Function<T, String> write) {
        String shown = IntStream.range(0, Math.min(entries.size(), MOST)).mapToObj(i -> "\n\n" + (i + 1) + ". " + write.apply(entries.get(i)))
                .collect(Collectors.joining());
        return entries.size() > MOST ? shown + "\n\nand " + (entries.size() - MOST) + " more in the dashboard" : shown;
    }

    /** Writes one sale. Calls contact and Rupees.format. */
    private static String sale(Sale s) {
        return s.vehicleName() + ", booking " + s.bookingNumber() + "\n   " + contact(s.customerName(), s.phone(), s.email())
                + "\n   " + (s.balance() == 0 ? "Paid in full: " + Rupees.format(s.paid())
                        : "Deposit paid: " + Rupees.format(s.paid()) + ", balance due: " + Rupees.format(s.balance()));
    }

    /** Writes one enquiry. Calls contact and in. */
    private static String enquiry(Pending p) {
        return contact(p.name(), p.phone(), p.email()) + "\n   " + (p.vehicleName() == null ? "No vehicle chosen yet" : p.vehicleName())
                + ", sent " + in(TIME, p.createdAt());
    }

    /** Puts the name, number and email on one line, and leaves out what is missing. */
    private static String contact(String name, String phone, String email) {
        return Stream.of(name, phone, email).filter(x -> x != null && !x.isBlank()).collect(Collectors.joining(", "));
    }
}
