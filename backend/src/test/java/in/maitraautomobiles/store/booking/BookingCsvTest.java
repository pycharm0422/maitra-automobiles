package in.maitraautomobiles.store.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import java.util.List;
import org.junit.jupiter.api.Test;

class BookingCsvTest {
    @Test
    void everyLineHasAsManyCellsAsTheHeadingAndTimesAreIndian() {
        BookingService bookings = mock(BookingService.class);
        when(bookings.itemsOf(any())).thenReturn(List.of(Samples.item(21), Samples.item(22)));
        var pickup = Samples.booking().request();
        pickup.email = null;
        String[] lines = new BookingCsv(bookings).write(List.of(Samples.booking().paid().build(), pickup.build())).split("\r\n");
        assertThat(lines).hasSize(3);
        assertThat(lines[0]).startsWith("\uFEFF\"Booking\",\"Status\"");
        for (String line : lines) {
            assertThat(line.split("\",\"")).hasSize(16);
        }
        assertThat(lines[1]).contains("\"2026-12-31 12:00", "\"Ola S1 X; Ola S1 X\"", "\"105000\",\"5000\",\"100000\"");
        assertThat(lines[2]).contains("\"Yes\",\"\",\"\",\"\",\"\"");
    }
}
