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

    @GetMapping("/overview")
    Overview overview() {
        return new Overview(reports.totals(), reports.topVehicles(), reports.lowStock());
    }

    @GetMapping("/carts")
    List<CartCount> carts() {
        return reports.carts();
    }

    @GetMapping("/customers")
    List<Customer> customers() {
        return reports.customers();
    }
}
