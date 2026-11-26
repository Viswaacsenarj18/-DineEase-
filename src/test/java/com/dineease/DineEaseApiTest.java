package com.dineease;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import com.dineease.repository.UserRepository;
import com.dineease.config.AdminSeeder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class DineEaseApiTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired AdminSeeder adminSeeder;
    @Autowired PasswordEncoder passwordEncoder;

    private long idOf(MvcResult r) throws Exception {
        Matcher m = Pattern.compile("\"id\":(\\d+)").matcher(r.getResponse().getContentAsString());
        m.find();
        return Long.parseLong(m.group(1));
    }

    private String json(long cust, long table, String date, String time, int dur, int guests) {
        return String.format("{\"customerId\":%d,\"tableId\":%d,\"reservationDate\":\"%s\",\"startTime\":\"%s\"," +
                "\"durationMinutes\":%d,\"guests\":%d,\"specialRequest\":\"test\"}", cust, table, date, time, dur, guests);
    }

    @Test
    void fullCrudFlow() throws Exception {
        // CREATE table + customer
        long tableId = idOf(mvc.perform(post("/api/tables").contentType(MediaType.APPLICATION_JSON)
                .content("{\"tableNumber\":\"A1\",\"capacity\":4,\"location\":\"Indoor\"}"))
                .andExpect(status().isCreated()).andReturn());
        long custId = idOf(mvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Test User\",\"email\":\"t@x.com\",\"phone\":\"9876543210\"}"))
                .andExpect(status().isCreated()).andReturn());

        // duplicate + validation
        mvc.perform(post("/api/tables").contentType(MediaType.APPLICATION_JSON)
                .content("{\"tableNumber\":\"a1\",\"capacity\":2,\"location\":\"Indoor\"}")).andExpect(status().isConflict());
        mvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"\",\"email\":\"bad\",\"phone\":\"1\"}")).andExpect(status().isBadRequest());

        String d = LocalDate.now().plusDays(2).toString();

        // CREATE reservation
        long resId = idOf(mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON)
                .content(json(custId, tableId, d, "19:00", 90, 4)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.endTime").value("20:30")).andReturn());

        // overlap -> 409 ; adjacent -> ok ; too many guests -> 400 ; past -> 400
        mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON)
                .content(json(custId, tableId, d, "20:00", 60, 2))).andExpect(status().isConflict());
        mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON)
                .content(json(custId, tableId, d, "20:30", 60, 2))).andExpect(status().isCreated());
        mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON)
                .content(json(custId, tableId, d, "12:00", 60, 9))).andExpect(status().isBadRequest());
        mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON)
                .content(json(custId, tableId, LocalDate.now().minusDays(1).toString(), "12:00", 60, 2)))
                .andExpect(status().isBadRequest());

        // availability
        mvc.perform(get("/api/tables/available").param("date", d).param("time", "19:30").param("duration", "60").param("guests", "2"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/tables/available").param("date", d).param("time", "13:00").param("duration", "60").param("guests", "2"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));

        // READ / UPDATE / PATCH status
        mvc.perform(get("/api/reservations/" + resId)).andExpect(status().isOk()).andExpect(jsonPath("$.customer.name").value("Test User"));
        mvc.perform(put("/api/reservations/" + resId).contentType(MediaType.APPLICATION_JSON)
                .content(json(custId, tableId, d, "18:00", 60, 3))).andExpect(status().isOk()).andExpect(jsonPath("$.guests").value(3));
        mvc.perform(patch("/api/reservations/" + resId + "/status").param("value", "CANCELLED"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
        mvc.perform(patch("/api/reservations/" + resId + "/status").param("value", "BOGUS")).andExpect(status().isBadRequest());

        // cannot delete table / customer in use
        mvc.perform(delete("/api/tables/" + tableId)).andExpect(status().isConflict());
        mvc.perform(delete("/api/customers/" + custId)).andExpect(status().isConflict());

        // DELETE reservations, then table + customer
        mvc.perform(get("/api/reservations")).andExpect(status().isOk());
        mvc.perform(delete("/api/reservations/" + resId)).andExpect(status().isNoContent());
        mvc.perform(get("/api/reservations/" + resId)).andExpect(status().isNotFound());
        mvc.perform(get("/api/dashboard")).andExpect(status().isOk()).andExpect(jsonPath("$.totalTables").value(1));
    }

    @Test
    void defaultAdminCanLogInAndInvalidPasswordIsRejected() throws Exception {
        var admin = users.findByUsernameIgnoreCase("admin").orElseThrow();
        admin.setPassword(passwordEncoder.encode("Admin@123"));
        users.saveAndFlush(admin);
        adminSeeder.run();

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin@123\"}"))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"Admin@123\"}"))
                .andExpect(status().isUnauthorized());

        admin = users.findByUsernameIgnoreCase("admin").orElseThrow();
        assertNotNull(admin.getCreatedAt());
        assertNotEquals("admin@123", admin.getPassword());
    }
}
