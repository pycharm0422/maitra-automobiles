package in.maitraautomobiles.store.enquiry;

import in.maitraautomobiles.store.common.Phone;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class EnquiryRepository {
    /** What gets saved. The pincode is known only for INTEREST, and the email and message only for QUESTION. */
    record NewEnquiry(String kind, Long vehicleId, String name, String phone, String email, String pincode, String message) {}

    record Enquiry(long id, String kind, String vehicleName, String name, String phone, String email, String pincode, String message,
                   String status, OffsetDateTime createdAt) {}

    private final JdbcClient db;

    EnquiryRepository(JdbcClient db) {
        this.db = db;
    }

    /** Reads every enquiry with the name of its vehicle, newest first. */
    List<Enquiry> findAll() {
        return db.sql("""
                select e.id, e.kind, v.brand || ' ' || v.name as vehicle_name, e.name, e.phone, e.email, e.pincode, e.message,
                       e.status, e.created_at
                from enquiries e left join vehicles v on v.id = e.vehicle_id order by e.id desc""")
                .query(Enquiry.class).list();
    }

    /** Counts the enquiries from one internet address in the last hour. */
    int sentInLastHour(String ip) {
        return db.sql("select count(*) from enquiries where ip = ? and created_at > now() - interval '1 hour'")
                .param(ip).query(Integer.class).single();
    }

    /** Stores an enquiry. Calls Phone.local. */
    void add(NewEnquiry in, Long userId, String ip) {
        db.sql("""
                insert into enquiries (kind, vehicle_id, user_id, name, phone, email, pincode, message, ip)
                values (:kind, :vehicle, :user, :name, :phone, :email, :pincode, :message, :ip)""")
                .param("kind", in.kind()).param("vehicle", in.vehicleId(), Types.BIGINT)
                .param("user", userId, Types.BIGINT)
                .param("name", in.name().trim())
                .param("phone", Phone.local(in.phone()))
                .param("email", in.email(), Types.VARCHAR)
                .param("pincode", in.pincode(), Types.VARCHAR).param("message", in.message().trim())
                .param("ip", ip).update();
    }

    /** Stores the new status. Returns false when the enquiry does not exist. */
    boolean changeStatus(long id, String status) {
        return db.sql("update enquiries set status = ? where id = ?").params(status, id).update() == 1;
    }
}
