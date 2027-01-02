package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.vehicle.Vehicle;

/** How much a customer pays online when they book from their cart. */
public enum PayPlan {
    /** The deposit that the admin has set for each vehicle. The rest is paid at the store. */
    DEPOSIT {
        /** Gives the vehicle's deposit. */
        @Override
        long amountFor(Vehicle vehicle) {
            return vehicle.deposit();
        }
    },
    /** The whole price, so nothing is left to pay at the store. */
    FULL {
        /** Gives the vehicle's price. */
        @Override
        long amountFor(Vehicle vehicle) {
            return vehicle.price();
        }
    };

    /** Says what to pay online for this vehicle, in rupees. */
    abstract long amountFor(Vehicle vehicle);
}
