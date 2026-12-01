package com.rin.lazer;

/** 12 тёмных строгих тем. */
final class Palette {

    static final class Theme {
        final String name;
        final int top, bottom, accent, accent2;

        Theme(String name, int top, int bottom, int accent, int accent2) {
            this.name = name;
            this.top = top;
            this.bottom = bottom;
            this.accent = accent;
            this.accent2 = accent2;
        }
    }

    static final int TEXT = 0xFFF2F4F7;
    static final int SUB = 0xFF9AA3AF;

    static final Theme[] ALL = {
            new Theme("Графит", 0xFF14161A, 0xFF0A0B0D, 0xFF4FD1C5, 0xFF2B8A9B),
            new Theme("Обсидиан", 0xFF0D0D12, 0xFF000000, 0xFFB388FF, 0xFF6A3FD1),
            new Theme("Полночь", 0xFF0B1426, 0xFF050A14, 0xFF4D9DFF, 0xFF1F5FBF),
            new Theme("Сталь", 0xFF1A1F26, 0xFF0E1116, 0xFFA7B4C6, 0xFF6B7A8F),
            new Theme("Изумруд", 0xFF08201A, 0xFF03100C, 0xFF2EE59D, 0xFF138A5E),
            new Theme("Бордо", 0xFF24090F, 0xFF0F0407, 0xFFFF4D6D, 0xFFA1213E),
            new Theme("Индиго", 0xFF12123A, 0xFF070718, 0xFF7C83FF, 0xFF3A3FB8),
            new Theme("Янтарь", 0xFF221708, 0xFF0E0A03, 0xFFFFB43B, 0xFFB57312),
            new Theme("Титан", 0xFF1E1E1E, 0xFF0B0B0B, 0xFFE0E0E0, 0xFF8A8A8A),
            new Theme("Бирюза", 0xFF06232A, 0xFF02100F, 0xFF19D3DA, 0xFF0E7C86),
            new Theme("Лазер", 0xFF1A0505, 0xFF070000, 0xFFFF2A2A, 0xFFA30F0F),
            new Theme("Ультрафиолет", 0xFF1B0A2E, 0xFF0A0414, 0xFFE040FB, 0xFF8E24AA),
    };

    static int alpha(int c, int a) {
        return (c & 0x00FFFFFF) | (a << 24);
    }

    private Palette() {
    }
}
