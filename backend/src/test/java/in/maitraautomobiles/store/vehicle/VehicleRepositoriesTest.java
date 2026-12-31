package in.maitraautomobiles.store.vehicle;

import static org.assertj.core.api.Assertions.assertThat;

import in.maitraautomobiles.store.DatabaseTest;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** VehicleRepository, JdbcVehicleStock and JdbcPhotoStore against a real PostgreSQL. */
class VehicleRepositoriesTest extends DatabaseTest {
    @Autowired VehicleRepository vehicles;
    @Autowired VehicleStock stock;
    @Autowired PhotoStore photos;

    /** Reads how many of a vehicle can be sold. */
    private long left(long id) {
        return number("select stock from vehicles where id = " + id);
    }

    @Test
    void aVehicleIsStoredTidiedAndChanged() {
        var in = new VehicleInput(" S1 X ", " Ola ", null, "SCOOTER", 2026, 0, " Red ", null, 105000, 5000, 2, 242, null, new BigDecimal("3.97"), null);
        long id = vehicles.insert(in);
        assertThat(vehicles.find(id)).get().satisfies(v -> {
            assertThat(v.fullName()).isEqualTo("Ola S1 X");
            assertThat(v.colour()).isEqualTo("Red");
            assertThat(v.tagline()).isEmpty();
            assertThat(v.batteryKwh()).isEqualByComparingTo("3.97");
            assertThat(v.topSpeed()).isNull();
            assertThat(v.imageIds()).isEmpty();
        });
        assertThat(vehicles.update(id, new VehicleInput("S1 X", "Ola", "", "MOTORCYCLE", 2026, 0, "", "", 99000, 5000, 0, null, 90, null, null))).isTrue();
        assertThat(vehicles.find(id)).get().satisfies(v -> assertThat(v.price() + v.category() + v.rangeKm()).isEqualTo("99000MOTORCYCLEnull"));
        assertThat(vehicles.update(999, in)).isFalse();
    }

    @Test
    void soldOutVehiclesComeLastAndHiddenOnesDisappear() {
        long soldOut = addVehicle("A", 0);
        long inStock = addVehicle("B", 1);
        assertThat(vehicles.findAll()).extracting(Vehicle::id).containsExactly(inStock, soldOut);
        long asha = addUser("asha@example.com", null);
        change("insert into cart_items (user_id, vehicle_id) values (%d, %d)".formatted(asha, inStock));
        assertThat(vehicles.findInCart(asha)).extracting(Vehicle::id).containsExactly(inStock);
        assertThat(vehicles.hide(inStock)).isTrue();
        assertThat(vehicles.hide(inStock)).isFalse();
        assertThat(vehicles.find(inStock)).isEmpty();
        assertThat(vehicles.findInCart(asha)).isEmpty();
        assertThat(vehicles.everHad("Ola", "B")).isTrue();
        assertThat(vehicles.everHad("Ola", "C")).isFalse();
    }

    @Test
    void stockIsTakenFromAllOrNone() {
        long two = addVehicle("A", 2);
        long none = addVehicle("B", 0);
        long hidden = addVehicle("C", 5);
        vehicles.hide(hidden);
        assertThat(stock.takeOneOfEach(List.of(two, none))).isFalse();
        assertThat(stock.takeOneOfEach(List.of(two, hidden))).isFalse();
        assertThat(stock.takeOneOfEach(List.of(two, 999L))).isFalse();
        assertThat(left(two)).isEqualTo(2);
        assertThat(stock.takeOneOfEach(List.of(two))).isTrue();
        assertThat(left(two)).isEqualTo(1);
        stock.giveBackOneOfEach(List.of(two, none));
        assertThat(left(two)).isEqualTo(2);
        assertThat(left(none)).isEqualTo(1);
    }

    @Test
    void aPhotoBelongsToOneVehicle() {
        long a = addVehicle("A", 1);
        long b = addVehicle("B", 1);
        photos.add(a, new PhotoStore.Photo("image/png", new byte[] {1, 2, 3}));
        long photo = vehicles.find(a).orElseThrow().imageIds().getFirst();
        assertThat(photos.find(photo)).get().satisfies(p -> assertThat(p.data()).containsExactly(1, 2, 3));
        photos.remove(b, photo);
        assertThat(photos.countFor(a)).isEqualTo(1);
        photos.remove(a, photo);
        assertThat(photos.countFor(a)).isZero();
        assertThat(photos.find(photo)).isEmpty();
    }
}
