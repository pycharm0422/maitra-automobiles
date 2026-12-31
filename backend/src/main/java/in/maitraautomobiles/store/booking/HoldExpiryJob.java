package in.maitraautomobiles.store.booking;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Puts vehicles back on sale when nobody paid in time. */
@Component
public class HoldExpiryJob {
    private final VehicleHolds holds;

    HoldExpiryJob(VehicleHolds holds) {
        this.holds = holds;
    }

    /**
     * Ends the bookings that nobody paid in time. Spring calls it every five minutes. Calls
     * VehicleHolds.releaseOverdue.
     */
    @Scheduled(fixedDelayString = "PT5M", initialDelayString = "PT1M")
    public void run() {
        holds.releaseOverdue();
    }
}
