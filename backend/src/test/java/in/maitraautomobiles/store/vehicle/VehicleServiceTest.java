package in.maitraautomobiles.store.vehicle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

/** VehicleService, PhotoService, ImageType, the vehicle form and the two controllers. */
class VehicleServiceTest {
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0, 0, 0, 0, 0};
    private final VehicleRepository repository = mock(VehicleRepository.class);
    private final PhotoStore store = mock(PhotoStore.class);
    private final VehicleService vehicles = new VehicleService(repository);
    private final PhotoService photos = new PhotoService(store, vehicles);
    private final AdminVehicleController admin = new AdminVehicleController(vehicles, photos);
    private final VehicleController website = new VehicleController(vehicles, photos);

    @BeforeEach
    void oneVehicle() {
        when(repository.find(22)).thenReturn(Optional.of(Samples.vehicle(22, 1)));
    }

    /** Fills in the vehicle form. */
    private static VehicleInput input(String category, long price, long deposit, int stock, Integer rangeKm, BigDecimal battery) {
        return new VehicleInput("S1 X", "Ola", null, category, 2026, 0, null, null, price, deposit, stock, rangeKm, null, battery, null);
    }

    @Test
    void aVehicleThatDoesNotExistIsNotFoundEverywhere() {
        for (Runnable use : List.<Runnable>of(() -> website.one(1), () -> admin.update(1, null), () -> admin.delete(1),
                () -> photos.add(1, PNG))) {
            assertThatThrownBy(use::run).hasMessage("This vehicle was not found.");
        }
    }

    @Test
    void addingChangingAndDeletingAnswerWithTheVehicle() {
        var in = input("SCOOTER", 105000, 5000, 1, null, null);
        when(repository.insert(in)).thenReturn(22L);
        when(repository.update(22, in)).thenReturn(true);
        when(repository.hide(22)).thenReturn(true);
        assertThat(admin.create(in).id()).isEqualTo(22);
        assertThat(admin.update(22, in).id()).isEqualTo(22);
        admin.delete(22);
        verify(repository).hide(22);
        website.all();
        verify(repository).findAll();
        assertThat(website.one(22).fullName()).isEqualTo("Ola S1 X");
    }

    @Test
    void aVehicleHasUpToEightPhotos() throws Exception {
        when(store.countFor(22)).thenReturn(7, 8);
        admin.addPhoto(22, new MockMultipartFile("file", "x.exe", "text/plain", PNG));
        verify(store).add(org.mockito.ArgumentMatchers.eq(22L), org.mockito.ArgumentMatchers.argThat(p -> p.contentType().equals("image/png")));
        assertThatThrownBy(() -> photos.add(22, PNG)).hasMessageContaining("up to 8 photos");
        admin.removePhoto(22, 5);
        verify(store).remove(22, 5);
    }

    @Test
    void thePhotosOwnBytesDecideItsType() {
        assertThat(ImageType.of(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0})).isEqualTo("image/jpeg");
        assertThat(ImageType.of("RIFF1234WEBPxx".getBytes())).isEqualTo("image/webp");
        for (String bad : new String[] {"", "RIFF1234WAVExx", "<svg onload=alert(1)>", "GIF89a1234567"}) {
            assertThatThrownBy(() -> photos.add(22, bad.getBytes())).hasMessageContaining("JPG, PNG or WebP");
        }
        verify(store, never()).add(anyLong(), any());
    }

    @Test
    void browsersMayKeepAPhoto() {
        when(store.find(5)).thenReturn(Optional.of(new PhotoStore.Photo("image/png", PNG)));
        var reply = website.photo(5);
        assertThat(reply.getHeaders().getContentType()).hasToString("image/png");
        assertThat(reply.getHeaders().getCacheControl()).contains("max-age=31536000", "immutable");
        assertThatThrownBy(() -> website.photo(6)).hasMessage("This photo was not found.");
    }

    @Test
    void theFormStopsImpossibleVehicles() {
        var validator = Validation.buildDefaultValidatorFactory().getValidator();
        assertThat(validator.validate(input("SCOOTER", 105000, 105000, 0, 242, new BigDecimal("4.0")))).isEmpty();
        assertThat(validator.validate(input("CAR", 5000, 6000, -1, 0, new BigDecimal("1000")))).extracting(v -> v.getMessage())
                .containsExactlyInAnyOrder("Choose scooter or bike.", "The booking deposit cannot be more than the price.", "Stock cannot be negative.",
                        "Check the range.", "Check the battery size.");
    }
}
