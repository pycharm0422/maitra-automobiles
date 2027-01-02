package in.maitraautomobiles.store.report;

import in.maitraautomobiles.store.common.AppProperties;
import in.maitraautomobiles.store.common.IndiaTime;
import in.maitraautomobiles.store.mail.EmailMessage;
import in.maitraautomobiles.store.mail.EmailQueue;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Emails the admins every morning at 9 in India: the vehicles bought since the last report, and the people whose
 * enquiries are pending.
 */
@Component
public class DailyReportJob {
    private final DailyReportRepository reports;
    private final EmailQueue queue;
    private final AppProperties props;

    DailyReportJob(DailyReportRepository reports, EmailQueue queue, AppProperties props) {
        this.reports = reports;
        this.queue = queue;
        this.props = props;
    }

    /**
     * Sends the report of today. Spring calls it at 9 AM and then every ten minutes until midnight, and only the first
     * call of a day sends. So a server that was off at 9 sends the report soon after it starts. Calls send.
     */
    @Scheduled(cron = "${app.daily-report-cron}", zone = "Asia/Kolkata")
    public void run() {
        send(OffsetDateTime.now(IndiaTime.ZONE));
    }

    /**
     * Sends the report once for each day. Calls DailyReportRepository.sent, lastSent, sales, pendingEnquiries and claim,
     * DailyReportText.write and EmailQueue.add.
     */
    void send(OffsetDateTime now) {
        LocalDate day = now.atZoneSameInstant(IndiaTime.ZONE).toLocalDate();
        if (props.adminEmails().isEmpty() || reports.sent(day)) {
            return;
        }
        OffsetDateTime since = reports.lastSent(now);
        var report = DailyReportText.write(reports.sales(since, now), reports.pendingEnquiries(), since, now, props.baseUrl());
        // Everything is read before the day is marked, so a problem above leaves the report for the next call.
        if (reports.claim(day, now)) {
            props.adminEmails().forEach(admin -> queue.add(new EmailMessage(admin, report.subject(), report.text())));
        }
    }
}
