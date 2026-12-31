package in.maitraautomobiles.store.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.vehicle.VehicleCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

/** CartService and CartController. */
class CartTest {
    private final CartRepository repository = mock(CartRepository.class);
    private final VehicleCatalog vehicles = mock(VehicleCatalog.class);
    private final CartController cart = new CartController(new CartService(repository, vehicles));

    @Test
    void everyCallAnswersWithTheWholeCart() {
        when(vehicles.get(22)).thenReturn(Samples.vehicle(22, 1));
        when(vehicles.inCartOf(7)).thenReturn(List.of(Samples.vehicle(22, 1)));
        assertThat(cart.add(22, Samples.customer(7))).hasSize(1).isEqualTo(cart.show(Samples.customer(7)));
        verify(repository).add(7, 22);
        assertThat(cart.remove(22, Samples.customer(7))).hasSize(1);
        verify(repository).remove(7, 22);
    }

    @Test
    void aSoldOutVehicleStaysOut() {
        when(vehicles.get(22)).thenReturn(Samples.vehicle(22, 0));
        assertThatThrownBy(() -> cart.add(22, Samples.customer(7))).hasMessageContaining("not available");
        verify(repository, never()).add(anyLong(), anyLong());
    }
}
