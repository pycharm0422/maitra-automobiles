package in.maitraautomobiles.store.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.mail.EmailMessage;
import in.maitraautomobiles.store.report.DailyReportRepository.Pending;
import in.maitraautomobiles.store.report.DailyReportRepository.Sale;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;

/** When the daily report goes out, and what it says. */
class DailyReportTest {
    private static final OffsetDateTime NINE = OffsetDateTime.parse("2027-01-02T09:00:00+05:30");
    private static final LocalDate DAY = LocalDate.of(2027, 1, 2);
    private static final Sale DEPOSIT = new Sale("Ola S1 X", "MA27-1001", "Asha", "9876543210", "asha@example.com", 5000, 100000);
    private static final Sale FULL = new Sale("Ola Roadster", "MA27-1002", "Ravi", "9811111111", null, 105000, 0);
    private static final Pending QUESTION = new Pending("Meera", "9822222222", "meera@example.com", "Ola S1 X", NINE.minusDays(3));

    private final DailyReportRepository reports = mock(DailyReportRepository.class);
    private final List<EmailMessage> sent = new ArrayList<>();

    /** Runs the job at this time, with these admins. */
    private void runAt(OffsetDateTime now, String... admins) {
        var settings = new Samples.Settings();
        settings.adminEmails = List.of(admins);
        new DailyReportJob(reports, sent::add, settings.build()).send(now);
    }

    @Test
    void everyAdminGetsTheSalesSinceTheLastReportAndThePendingEnquiries() {
        when(reports.lastSent(NINE)).thenReturn(NINE.minusDays(1));
        when(reports.sales(NINE.minusDays(1), NINE)).thenReturn(List.of(DEPOSIT, FULL));
        when(reports.pendingEnquiries()).thenReturn(List.of(QUESTION));
        when(reports.claim(DAY, NINE)).thenReturn(true);
        runAt(NINE, "boss@example.com", "manager@example.com");
        assertThat(sent).extracting(EmailMessage::to).containsExactly("boss@example.com", "manager@example.com");
        assertThat(sent.getFirst().subject()).isEqualTo("Daily report, 2 Jan 2027: 2 vehicles bought, 1 enquiry pending");
        assertThat(sent.getFirst().text()).contains("Vehicles bought since 1 Jan, 9:00 AM: 2",
                "1. Ola S1 X, booking MA27-1001\n   Asha, 9876543210, asha@example.com\n   Deposit paid: ₹5,000, balance due: ₹1,00,000",
                "2. Ola Roadster, booking MA27-1002\n   Ravi, 9811111111\n   Paid in full: ₹1,05,000",
                "Enquiries pending: 1\n\n1. Meera, 9822222222, meera@example.com\n   Ola S1 X, sent 30 Dec, 9:00 AM",
                "https://store.example/admin/enquiries");
    }

    @Test
    void theReportGoesOutOnceADay() {
        when(reports.sent(DAY)).thenReturn(true);
        runAt(NINE, "boss@example.com");
        assertThat(sent).isEmpty();
    }

    @Test
    void ofTwoServersOnlyOneSends() {
        when(reports.lastSent(any())).thenReturn(NINE.minusDays(1));
        when(reports.claim(DAY, NINE)).thenReturn(false);
        runAt(NINE, "boss@example.com");
        assertThat(sent).isEmpty();
    }

    @Test
    void withoutAnAdminEmailNothingHappens() {
        runAt(NINE);
        verifyNoInteractions(reports);
    }

    @Test
    void aQuietDayAndAPersonWithoutAVehicleAreWrittenToo() {
        var report = DailyReportText.write(List.of(), List.of(new Pending("Dev", "9833333333", null, null, NINE)), NINE, NINE, "https://x");
        assertThat(report.subject()).endsWith("0 vehicles bought, 1 enquiry pending");
        assertThat(report.text()).contains("Dev, 9833333333\n   No vehicle chosen yet, sent 2 Jan, 9:00 AM");
    }

    @Test
    void aVeryLongListIsCut() {
        var report = DailyReportText.write(List.of(), Collections.nCopies(103, QUESTION), NINE, NINE, "https://x");
        assertThat(report.text()).contains("Enquiries pending: 103", "\n100. Meera", "and 3 more in the dashboard").doesNotContain("101. Meera");
    }

    @Test
    void theFirstRunOfADayIsAtNineInIndia() throws Exception {
        var timetable = DailyReportJob.class.getMethod("run").getAnnotation(Scheduled.class);
        assertThat(timetable.zone()).isEqualTo("Asia/Kolkata");
        var yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        var cron = CronExpression.parse(yaml.getObject().getProperty("app.daily-report-cron"));
        assertThat(cron.next(DAY.atTime(0, 0))).isEqualTo(DAY.atTime(9, 0));
        assertThat(cron.next(DAY.atTime(9, 0))).isEqualTo(DAY.atTime(9, 10));
        assertThat(cron.next(DAY.atTime(23, 50))).isEqualTo(DAY.plusDays(1).atTime(9, 0));
    }
}
