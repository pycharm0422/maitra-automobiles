package in.maitraautomobiles.store.enquiry;

import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.common.AppProperties;
import in.maitraautomobiles.store.enquiry.EnquiryRepository.NewEnquiry;
import in.maitraautomobiles.store.vehicle.VehicleCatalog;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
class EnquiryService {
    private static final List<String> STATUSES = List.of("NEW", "CONTACTED", "CLOSED");

    private final EnquiryRepository enquiries;
    private final VehicleCatalog vehicles;
    private final int maxPerHour;

    EnquiryService(EnquiryRepository enquiries, VehicleCatalog vehicles, AppProperties props) {
        this.enquiries = enquiries;
        this.vehicles = vehicles;
        this.maxPerHour = props.enquiriesPerHour();
    }

    /** Saves a question from the enquiry form. Calls save. */
    void send(EnquiryInput in, Long userId, String ip) {
        save(new NewEnquiry("QUESTION", in.vehicleId(), in.name(), in.phone(), in.email(), null, in.message()), userId, ip);
    }

    /** Saves the short "I am interested" form. Calls save. */
    void interested(InterestInput in, Long userId, String ip) {
        save(new NewEnquiry("INTEREST", in.vehicleId(), in.name(), in.phone(), null, in.pincode(), ""), userId, ip);
    }

    /**
     * Stores an enquiry, unless this internet address has sent too many or the vehicle does not exist. Calls
     * EnquiryRepository.sentInLastHour, VehicleCatalog.get and EnquiryRepository.add.
     */
    private void save(NewEnquiry in, Long userId, String ip) {
        if (enquiries.sentInLastHour(ip) >= maxPerHour) {
            throw ApiException.tooMany("You have sent several enquiries already. We will get back to you soon.");
        }
        if (in.vehicleId() != null) {
            vehicles.get(in.vehicleId());
        }
        enquiries.add(in, userId, ip);
    }

    /** Gives every enquiry. Calls EnquiryRepository.findAll. */
    List<EnquiryRepository.Enquiry> all() {
        return enquiries.findAll();
    }

    /** Checks and stores the status that the admin chose. Calls EnquiryRepository.changeStatus. */
    void changeStatus(long id, String status) {
        if (!STATUSES.contains(status)) {
            throw ApiException.badRequest("Choose a valid status.");
        }
        if (!enquiries.changeStatus(id, status)) {
            throw ApiException.notFound("This enquiry");
        }
    }
}
