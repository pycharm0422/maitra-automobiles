package in.maitraautomobiles.store.enquiry;

import static org.assertj.core.api.Assertions.assertThat;

import in.maitraautomobiles.store.DatabaseTest;
import in.maitraautomobiles.store.enquiry.EnquiryRepository.NewEnquiry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class EnquiryRepositoryTest extends DatabaseTest {
    @Autowired EnquiryRepository enquiries;

    @Test
    void enquiriesAreStoredCountedAndMoved() {
        enquiries.add(new NewEnquiry("QUESTION", addVehicle("S1 X", 1), " Asha ", "+91 98765 43210", null, null, " Colours? "), null, "1.1.1.1");
        enquiries.add(new NewEnquiry("INTEREST", null, "Ravi", "9811111111", null, "411001", ""), addUser("ravi@example.com", null), "2.2.2.2");
        var all = enquiries.findAll();
        assertThat(all).extracting(e -> e.name() + "|" + e.vehicleName() + "|" + e.phone() + "|" + e.message() + "|" + e.status())
                .containsExactly("Ravi|null|9811111111||NEW", "Asha|Ola S1 X|9876543210|Colours?|NEW");
        assertThat(enquiries.sentInLastHour("1.1.1.1")).isEqualTo(1);
        assertThat(enquiries.sentInLastHour("3.3.3.3")).isZero();
        change("update enquiries set created_at = now() - interval '61 minutes'");
        assertThat(enquiries.sentInLastHour("1.1.1.1")).isZero();
        assertThat(enquiries.changeStatus(all.getFirst().id(), "CLOSED")).isTrue();
        assertThat(enquiries.changeStatus(999, "CLOSED")).isFalse();
    }
}
