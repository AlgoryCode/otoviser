package com.otoviser.backend.tag.publictag.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the landing page that a scanned windshield QR code opens. The page itself
 * reads the token from the URL and talks to {@link PublicTagController}.
 */
@Controller
public class PublicTagPageController {

    @GetMapping("/t/{qrToken}")
    public String tagPage() {
        return "forward:/tag.html";
    }
}
