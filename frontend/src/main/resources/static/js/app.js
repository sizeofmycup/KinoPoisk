/*
 * КиноПоиск — клиентская логика дневника.
 *
 * При статусе «Завершил» поля сезона и серии блокируются,
 * а значения подставляются по максимуму из каталога.
 */
(function () {
    'use strict';

    function applyStatus(form) {
        var status = form.querySelector('[data-progress-status]');
        if (!status) {
            return;
        }

        var season = form.querySelector('[data-progress-season]');
        var episode = form.querySelector('[data-progress-episode]');
        var maxSeason = form.getAttribute('data-max-season');
        var maxEpisode = form.getAttribute('data-max-episode');

        var completed = status.value === 'COMPLETED';

        [season, episode].forEach(function (input) {
            if (!input) {
                return;
            }
            input.disabled = completed;
            if (!completed) {
                return;
            }
            var max = input === season ? maxSeason : maxEpisode;
            if (max !== null && max !== undefined && max !== '' && max !== 'null') {
                input.value = max;
            }
        });
    }

    document.addEventListener('DOMContentLoaded', function () {
        var forms = document.querySelectorAll('[data-progress-form]');
        Array.prototype.forEach.call(forms, function (form) {
            var status = form.querySelector('[data-progress-status]');
            if (status) {
                status.addEventListener('change', function () {
                    applyStatus(form);
                });
            }
            applyStatus(form);
        });
    });
})();
