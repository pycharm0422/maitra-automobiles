package in.maitraautomobiles.store.report;

import in.maitraautomobiles.store.report.ReportRepository.CartCount;
import in.maitraautomobiles.store.report.ReportRepository.Customer;
import in.maitraautomobiles.store.report.ReportRepository.LowStock;
import in.maitraautomobiles.store.report.ReportRepository.TopVehicle;
import in.maitraautomobiles.store.report.ReportRepository.Totals;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
class ReportController {
    record Overview(Totals totals, List<TopVehicle> topVehicles, List<LowStock> lowStock) {}

    private final ReportRepository reports;

    ReportController(ReportRepository reports) {
        this.reports = reports;
    }

    /**
     * Gives the numbers of the dashboard's first page. Calls ReportRepository.totals, ReportRepository.topVehicles
     * and ReportRepository.lowStock.
     */
    @GetMapping("/overview")
    Overview overview() {
        return new Overview(reports.totals(), reports.topVehicles(), reports.lowStock());
    }

    /** Gives how many people have each vehicle in their cart. Calls ReportRepository.carts. */
    @GetMapping("/carts")
    List<CartCount> carts() {
        return reports.carts();
    }

    /** Gives every account with what it has booked. Calls ReportRepository.customers. */
    @GetMapping("/customers")
    List<Customer> customers() {
        return reports.customers();
    }
}
