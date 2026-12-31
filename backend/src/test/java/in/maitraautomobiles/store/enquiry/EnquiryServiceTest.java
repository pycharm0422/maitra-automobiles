package in.maitraautomobiles.store.enquiry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.common.StatusInput;
import in.maitraautomobiles.store.enquiry.EnquiryRepository.NewEnquiry;
import in.maitraautomobiles.store.vehicle.VehicleCatalog;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/** EnquiryService and its two controllers. */
class EnquiryServiceTest {
    private final EnquiryRepository repository = mock(EnquiryRepository.class);
    private final VehicleCatalog vehicles = mock(VehicleCatalog.class);
    private final EnquiryService service = new EnquiryService(repository, vehicles, Samples.settings());
    private final EnquiryController controller = new EnquiryController(service);
    private final EnquiryInput question = new EnquiryInput(22L, "Asha", "9876543210", null, "Colours?");
    private final InterestInput interest = new InterestInput(null, "Asha", "9876543210", "411001");

    @Test
    void visitorsAndCustomersCanAsk() {
        controller.send(question, null, new MockHttpServletRequest());
        verify(repository).add(new NewEnquiry("QUESTION", 22L, "Asha", "9876543210", null, null, "Colours?"), null, "127.0.0.1");
        controller.interested(interest, Samples.customer(7), new MockHttpServletRequest());
        verify(repository).add(new NewEnquiry("INTEREST", null, "Asha", "9876543210", null, "411001", ""), 7L, "127.0.0.1");
    }

    @Test
    void theSixthInAnHourIsRefused() {
        when(repository.sentInLastHour("ip")).thenReturn(4, 5);
        assertThatCode(() -> service.send(question, null, "ip")).doesNotThrowAnyException();
        assertThatThrownBy(() -> service.send(question, null, "ip")).hasMessageContaining("several enquiries");
        verify(repository).add(any(), isNull(), any());
    }

    @Test
    void aVehicleThatDoesNotExistIsRefused() {
        when(vehicles.get(22)).thenThrow(ApiException.notFound("This vehicle"));
        assertThatThrownBy(() -> service.send(question, null, "ip")).hasMessage("This vehicle was not found.");
        verify(repository, never()).add(any(), any(), any());
    }

    @Test
    void theAdminCanUseOnlyTheThreeStatuses() {
        var admin = new AdminEnquiryController(service);
        when(repository.changeStatus(1, "CLOSED")).thenReturn(true);
        admin.changeStatus(1, new StatusInput("CLOSED"));
        assertThatThrownBy(() -> admin.changeStatus(1, new StatusInput("SPAM"))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> admin.changeStatus(2, new StatusInput("CLOSED"))).hasMessageContaining("not found");
        admin.all();
        verify(repository).findAll();
    }

    @Test
    void theFormsNameTheirMistakes() {
        var validator = Validation.buildDefaultValidatorFactory().getValidator();
        assertThat(validator.validate(question)).isEmpty();
        assertThat(validator.validate(interest)).isEmpty();
        assertThat(validator.validate(new EnquiryInput(null, "", "12", "x", " "))).extracting(v -> v.getPropertyPath().toString())
                .containsOnly("name", "phone", "email", "message");
        assertThat(validator.validate(new InterestInput(null, "", "12", "000000"))).extracting(v -> v.getPropertyPath().toString())
                .containsOnly("name", "phone", "pincode");
    }
}
