package com.otoviser.backend.tag.vehicle;

import org.springframework.http.MediaType;

public record PhotoFile(byte[] content, MediaType mediaType) {
}
