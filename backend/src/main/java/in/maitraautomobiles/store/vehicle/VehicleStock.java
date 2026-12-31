package in.maitraautomobiles.store.vehicle;

import java.util.Collection;

/** Counts vehicles in and out. Bookings use this and nothing else to change stock. */
public interface VehicleStock {
    /** Takes one of every vehicle, or none of them. Returns false when any is sold out. */
    boolean takeOneOfEach(Collection<Long> vehicleIds);

    /** Puts one of every vehicle back in stock. */
    void giveBackOneOfEach(Collection<Long> vehicleIds);
}
