
package com.artvault.artvaultbackend.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class RegistrationController {

    // Direct free registration is disabled.
    // New users must submit a ₹20 payment request.

    @PostMapping("/register")
    public void register() {

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Direct registration is disabled. Please submit your ₹20 payment request."
        );
    }
}
