package com.otoviser.backend.market.service;

/** Check digits of Turkish tax numbers: VKN (10 digits) and TCKN (11 digits, used by sole traders). */
final class TaxNumbers {

    private TaxNumbers() {
    }

    static boolean isValid(String value) {
        if (value == null || !value.chars().allMatch(Character::isDigit)) {
            return false;
        }
        return switch (value.length()) {
            case 10 -> isValidVkn(value);
            case 11 -> isValidTckn(value);
            default -> false;
        };
    }

    static boolean isValidVkn(String vkn) {
        int sum = 0;
        for (int i = 0; i < 9; i++) {
            int digit = vkn.charAt(i) - '0';
            int shifted = (digit + 9 - i) % 10;
            if (shifted == 9) {
                sum += 9;
            } else if (shifted != 0) {
                int weighted = (shifted * (1 << (9 - i))) % 9;
                sum += weighted == 0 ? 9 : weighted;
            }
        }
        int check = (10 - sum % 10) % 10;
        return check == vkn.charAt(9) - '0';
    }

    static boolean isValidTckn(String tckn) {
        int[] d = tckn.chars().map(c -> c - '0').toArray();
        if (d[0] == 0) {
            return false;
        }
        int odd = d[0] + d[2] + d[4] + d[6] + d[8];
        int even = d[1] + d[3] + d[5] + d[7];
        int tenth = ((odd * 7 - even) % 10 + 10) % 10;
        int sum = 0;
        for (int i = 0; i < 10; i++) {
            sum += d[i];
        }
        return d[9] == tenth && d[10] == sum % 10;
    }
}
