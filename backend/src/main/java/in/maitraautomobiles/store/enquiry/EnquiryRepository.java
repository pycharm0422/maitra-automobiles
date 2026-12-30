package in.maitraautomobiles.store.enquiry;

import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class EnquiryRepository {
    record Enquiry(long id, String vehicleName, String name, String phone, String email, String message, String status,
                   OffsetDateTime createdAt) {}

    private final JdbcClient db;

    EnquiryRepository(JdbcClient db) {
        this.db = db;
    }

    List<Enquiry> findAll() {
        return db.sql("""
                select e.id, v.brand || ' ' || v.name as vehicle_name, e.name, e.phone, e.email, e.message, e.status,
                       e.created_at
                from enquiries e left join vehicles v on v.id = e.vehicle_id order by e.id desc""")
                .query(Enquiry.class).list();
    }

    int sentInLastHour(String ip) {
        return db.sql("select count(*) from enquiries where ip = ? and created_at > now() - interval '1 hour'")
                .param(ip).query(Integer.class).single();
    }

    void add(EnquiryInput in, Long userId, String ip) {
        db.sql("""
                insert into enquiries (vehicle_id, user_id, name, phone, email, message, ip)
                values (:vehicle, :user, :name, :phone, :email, :message, :ip)""")
                .param("vehicle", in.vehicleId(), Types.BIGINT).param("user", userId, Types.BIGINT)
                .param("name", in.name().trim()).param("phone", in.phone().trim())
                .param("email", in.email(), Types.VARCHAR).param("message", in.message().trim())
                .param("ip", ip).update();
    }

    boolean changeStatus(long id, String status) {
        return db.sql("update enquiries set status = ? where id = ?").params(status, id).update() == 1;
    }
}
