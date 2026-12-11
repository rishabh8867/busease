package com.busease;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

@SpringBootApplication
public class BusEaseApplication {
    public static void main(String[] args) {
        // Force UTC instead of relying on the OS-reported timezone name.
        // Windows can report "Asia/Calcutta" (an old IANA alias) while the
        // Postgres Docker image only recognizes the current name "Asia/Kolkata",
        // causing a FATAL error on every connection. Standard practice anyway:
        // store/process everything in UTC, convert to local time only at display.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(BusEaseApplication.class, args);
    }
}
