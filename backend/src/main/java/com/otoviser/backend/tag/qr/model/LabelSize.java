package com.otoviser.backend.tag.qr.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Printable label formats; sizes are in millimetres and both fit on one A4 sheet. */
@Getter
@RequiredArgsConstructor
public enum LabelSize {
    LARGE(2, 2, 90, 110, 70),
    SMALL(3, 3, 60, 82, 44);

    private final int columns;
    private final int rows;
    private final float widthMm;
    private final float heightMm;
    private final float qrMm;
}
