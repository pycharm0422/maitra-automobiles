package in.maitraautomobiles.store.enquiry;

import in.maitraautomobiles.store.common.StatusInput;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/enquiries")
class AdminEnquiryController {
    private final EnquiryService enquiries;

    AdminEnquiryController(EnquiryService enquiries) {
        this.enquiries = enquiries;
    }

    /** Gives every enquiry to the dashboard. Calls EnquiryService.all. */
    @GetMapping
    List<EnquiryRepository.Enquiry> all() {
        return enquiries.all();
    }

    /** Marks an enquiry as new, contacted or closed. Calls EnquiryService.changeStatus. */
    @PutMapping("/{id}/status")
    void changeStatus(@PathVariable long id, @Valid @RequestBody StatusInput in) {
        enquiries.changeStatus(id, in.status());
    }
}
