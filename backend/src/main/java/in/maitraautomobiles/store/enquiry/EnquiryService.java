package in.maitraautomobiles.store.enquiry;

import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.vehicle.VehicleCatalog;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
class EnquiryService {
    private static final int MAX_PER_HOUR = 5;
    private static final List<String> STATUSES = List.of("NEW", "CONTACTED", "CLOSED");

    private final EnquiryRepository enquiries;
    private final VehicleCatalog vehicles;

    EnquiryService(EnquiryRepository enquiries, VehicleCatalog vehicles) {
        this.enquiries = enquiries;
        this.vehicles = vehicles;
    }

    void send(EnquiryInput in, Long userId, String ip) {
        if (enquiries.sentInLastHour(ip) >= MAX_PER_HOUR) {
            throw ApiException.tooMany("You have sent several enquiries already. We will get back to you soon.");
        }
        if (in.vehicleId() != null) {
            vehicles.get(in.vehicleId());
        }
        enquiries.add(in, userId, ip);
    }

    List<EnquiryRepository.Enquiry> all() {
        return enquiries.findAll();
    }

    void changeStatus(long id, String status) {
        if (!STATUSES.contains(status)) {
            throw ApiException.badRequest("Choose a valid status.");
        }
        if (!enquiries.changeStatus(id, status)) {
            throw ApiException.notFound("This enquiry");
        }
    }
}
