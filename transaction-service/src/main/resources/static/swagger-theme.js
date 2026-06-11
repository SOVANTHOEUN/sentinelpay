(function () {
    'use strict';

    var PREF_KEY = 'sentinelpay-swagger-theme';
    var CSS_ID   = 'swagger-dark-css';
    var CSS_SRC  = '/swagger-dark.css';

    function isDark() {
        return localStorage.getItem(PREF_KEY) !== 'light';   // default: dark
    }

    function applyTheme(dark) {
        localStorage.setItem(PREF_KEY, dark ? 'dark' : 'light');
        var existing = document.getElementById(CSS_ID);
        if (dark && !existing) {
            var link = document.createElement('link');
            link.rel  = 'stylesheet';
            link.id   = CSS_ID;
            link.href = CSS_SRC;
            document.head.appendChild(link);
        } else if (!dark && existing) {
            existing.parentNode.removeChild(existing);
        }
    }

    // Runs synchronously while <head> is being parsed — no flash of light theme
    applyTheme(isDark());

    document.addEventListener('DOMContentLoaded', function () {
        var btn = document.createElement('button');
        btn.id = 'swagger-theme-toggle';

        Object.assign(btn.style, {
            position:     'fixed',
            top:          '12px',
            right:        '16px',
            zIndex:       '10000',
            padding:      '6px 16px',
            borderRadius: '20px',
            border:       '1px solid',
            fontSize:     '12px',
            fontFamily:   '-apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif',
            fontWeight:   '500',
            cursor:       'pointer',
            lineHeight:   '1.4',
            transition:   'background 0.15s, color 0.15s, border-color 0.15s'
        });

        function paint(dark) {
            if (dark) {
                btn.textContent   = '☀ Light mode';
                btn.style.background  = '#21262d';
                btn.style.color       = '#c9d1d9';
                btn.style.borderColor = '#30363d';
            } else {
                btn.textContent   = '🌙 Dark mode';
                btn.style.background  = '#f6f8fa';
                btn.style.color       = '#24292f';
                btn.style.borderColor = '#d0d7de';
            }
        }

        paint(isDark());

        btn.addEventListener('click', function () {
            var next = !isDark();
            applyTheme(next);
            paint(next);
        });

        document.body.appendChild(btn);
    });
}());
