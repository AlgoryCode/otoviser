package com.otoviser.backend.tag.qr.service;

import com.otoviser.backend.tag.TagProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class QrLinkFactory {

    private final TagProperties properties;

    public String linkFor(String qrToken) {
        return properties.publicBaseUrl() + "/t/" + qrToken;
    }
}
