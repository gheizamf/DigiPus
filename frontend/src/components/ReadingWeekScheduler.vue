<script setup lang="ts">
import { computed } from 'vue';
import Button from 'primevue/button';
import type { ReadingSchedule } from '@/data/readingSchedules';

const props = defineProps<{ schedules: readonly ReadingSchedule[] }>();
const selectedDate = defineModel<string>({ required: true });

const dateLabel = new Intl.DateTimeFormat('id-ID', { dateStyle: 'medium' });
const weekdayLabel = new Intl.DateTimeFormat('id-ID', { weekday: 'short' });
const numberLabel = new Intl.DateTimeFormat('id-ID', { day: 'numeric' });

function localKey(date: Date): string {
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, '0');
    const day = String(date.getDate()).padStart(2, '0');
    return [year, month, day].join('-');
}

const week = computed(() => {
    const monday = new Date(selectedDate.value + 'T12:00:00');
    monday.setDate(monday.getDate() - (monday.getDay() + 6) % 7);

    const counts = new Map<string, number>();
    for (const schedule of props.schedules) {
        counts.set(schedule.date, (counts.get(schedule.date) ?? 0) + 1);
    }

    return Array.from({ length: 7 }, (_, offset) => {
        const date = new Date(monday);
        date.setDate(date.getDate() + offset);
        return { date, key: localKey(date), count: counts.get(localKey(date)) ?? 0 };
    });
});

const weekLabel = computed(() => week.value
    .filter((_, index) => index === 0 || index === 6)
    .map((day) => dateLabel.format(day.date))
    .join(' – ')
);

function moveWeek(offset: number) {
    const date = new Date(selectedDate.value + 'T12:00:00');
    date.setDate(date.getDate() + offset * 7);
    selectedDate.value = localKey(date);
}
</script>

<template>
    <section class="reading-week" aria-label="Kalender mingguan">
        <div class="week-toolbar">
            <strong>{{ weekLabel }}</strong>
            <div class="week-controls">
                <Button type="button" icon="pi pi-chevron-left" aria-label="Minggu sebelumnya" severity="secondary" outlined @click="moveWeek(-1)" />
                <Button type="button" label="Hari ini" severity="secondary" outlined @click="selectedDate = localKey(new Date())" />
                <Button type="button" icon="pi pi-chevron-right" aria-label="Minggu berikutnya" severity="secondary" outlined @click="moveWeek(1)" />
            </div>
        </div>

        <div class="week-days" role="group" aria-label="Pilih tanggal">
            <button
                v-for="day in week"
                :key="day.key"
                type="button"
                class="week-day"
                :aria-pressed="selectedDate === day.key"
                :aria-label="dateLabel.format(day.date) + ', ' + day.count + ' jadwal'"
                @click="selectedDate = day.key"
            >
                <span>{{ weekdayLabel.format(day.date) }}</span>
                <strong>{{ numberLabel.format(day.date) }}</strong>
                <small>{{ day.count ? day.count + ' sesi' : '—' }}</small>
            </button>
        </div>
    </section>
</template>

<style scoped>
.reading-week { padding: clamp(.75rem, 3vw, 1.25rem); display: grid; gap: .85rem; border: 1px solid var(--surface-border); border-radius: var(--content-border-radius, .75rem); background: var(--surface-card); }
.week-toolbar, .week-controls { display: flex; flex-wrap: wrap; align-items: center; gap: .5rem; }
.week-toolbar { justify-content: space-between; }
.week-days { display: grid; grid-template-columns: repeat(7, minmax(0, 1fr)); gap: .35rem; }
.week-day { display: grid; justify-items: center; gap: .2rem; min-inline-size: 0; min-block-size: 4rem; padding: .35rem .05rem; background: var(--surface-card); color: var(--text-color); border: 1px solid var(--surface-border); border-radius: .5rem; cursor: pointer; }
.week-day:hover { background: var(--surface-hover); }
.week-day[aria-pressed="true"] { color: var(--primary-contrast-color, var(--p-primary-contrast-color)); background: var(--primary-color); border-color: var(--primary-color); }
.week-day:focus-visible { outline: 2px solid var(--primary-color); outline-offset: 2px; }
.week-day small { font-size: .7rem; }
</style>
