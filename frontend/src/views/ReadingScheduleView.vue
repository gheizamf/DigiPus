<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import ReadingWeekScheduler from '@/components/ReadingWeekScheduler.vue';
import { readingSchedules as schedules, removeSchedule, scheduleError, writeSchedule } from '@/data/readingSchedules';
import { RouterLink, useRoute } from 'vue-router';
import Button from 'primevue/button';
import Dialog from 'primevue/dialog';
import Message from 'primevue/message';
import InputText from 'primevue/inputtext';
import InputNumber from 'primevue/inputnumber';
import Select from 'primevue/select';
import { books } from '@/data/books';
import { useDemoAuth } from '@/composables/useDemoAuth';
import { useDemoLibrary } from '@/composables/useDemoLibrary';

const { memberId } = useDemoAuth();
const route = useRoute();
const { borrowedBookIds } = useDemoLibrary();

const borrowedBooks = computed(() =>
    books.filter((book) => borrowedBookIds.value.includes(book.id))
);

const orderedSchedules = computed(() => {
    const owner = memberId.value;

    if (owner === null) {
        return [];
    }

    return schedules.value
        .filter((schedule) => schedule.memberId === owner)
        .sort((first, second) =>
            `${first.date}T${first.time}`.localeCompare(`${second.date}T${second.time}`)
        );
});

const scheduleView = ref<'week' | 'list'>('week');
const today = new Date();
const selectedDate = ref([
    today.getFullYear(), String(today.getMonth() + 1).padStart(2, '0'), String(today.getDate()).padStart(2, '0')
].join('-'));
watch(() => route.query.tanggal, (value) => {
    if (typeof value === 'string' && /^[0-9]{4}-[0-9]{2}-[0-9]{2}$/.test(value) && Number.isFinite(Date.parse(value + 'T12:00:00'))) {
        selectedDate.value = value;
        scheduleView.value = 'week';
    }
}, { immediate: true });
const visibleSchedules = computed(() => scheduleView.value === 'list'
    ? orderedSchedules.value
    : orderedSchedules.value.filter((schedule) => schedule.date === selectedDate.value));

const bookId = ref('');
const date = ref('');
const time = ref('');
const target = ref('');
const durationMinutes = ref<number | null>(30);
const reminderMinutes = ref<number | null>(10);
const editingId = ref<number | null>(null);
const deleteId = ref<number | null>(null);
const showDeleteDialog = ref(false);
const feedback = ref('');
const formError = ref('');
const showForm = ref(false);
const reminderOptions = [
    { label: 'Tanpa pengingat', minutes: null },
    { label: '5 menit sebelumnya', minutes: 5 },
    { label: '10 menit sebelumnya', minutes: 10 },
    { label: '30 menit sebelumnya', minutes: 30 }
];

const dayFormatter = new Intl.DateTimeFormat('id-ID', { day: 'numeric' });
const monthFormatter = new Intl.DateTimeFormat('id-ID', { month: 'short' });

function openCreate() {
    resetForm();
    if (scheduleView.value === 'week') date.value = selectedDate.value;
    formError.value = '';
    showForm.value = true;
}

const scheduleToDelete = computed(() =>
    orderedSchedules.value.find((schedule) => schedule.id === deleteId.value)
);

const dateFormatter = new Intl.DateTimeFormat('id-ID', {
    dateStyle: 'long'
});

function bookTitle(id: string): string {
    return books.find((book) => book.id === id)?.title ?? 'Buku tidak ditemukan';
}

function formatDate(value: string): string {
    return dateFormatter.format(new Date(`${value}T00:00:00`));
}

function resetForm() {
    editingId.value = null;
    bookId.value = '';
    date.value = '';
    time.value = '';
    target.value = '';
    durationMinutes.value = 30;
    reminderMinutes.value = 10;
}

function cancelEdit() {
    showForm.value = false;
}

watch(memberId, () => {
    resetForm();
    showForm.value = false;
    formError.value = '';
    deleteId.value = null;
    showDeleteDialog.value = false;
    feedback.value = '';
});

const scheduleBusy = ref(false);

async function saveSchedule() {
    if (scheduleBusy.value) return;
    formError.value = '';
    const owner = memberId.value;

    if (owner === null) {
        return;
    }

    if (!borrowedBooks.value.some((book) => book.id === bookId.value)) {
        formError.value = 'Pilih buku yang sedang kamu pinjam.';
        return;
    }

    if (!date.value || !time.value) {
        formError.value = 'Isi tanggal dan jam terlebih dahulu.';
        return;
    }

    if (durationMinutes.value === null || !Number.isSafeInteger(durationMinutes.value) || durationMinutes.value < 1 || durationMinutes.value > 480) {
        formError.value = 'Masukkan durasi antara 1 dan 480 menit.';
        return;
    }

    const fields = {
        durationMinutes: durationMinutes.value,
        reminderMinutes: reminderMinutes.value,
        bookId: bookId.value,
        date: date.value,
        time: time.value,
        target: target.value.trim()
    };

    scheduleBusy.value = true;
    try {
        await writeSchedule(editingId.value, fields);
        if (memberId.value !== owner) return;
        feedback.value = 'Jadwal membaca berhasil disimpan.';
    } catch (cause) {
        formError.value = cause instanceof Error ? cause.message : 'Jadwal gagal disimpan. Coba lagi.';
        return;
    } finally {
        scheduleBusy.value = false;
    }

    selectedDate.value = fields.date;
    resetForm();
    showForm.value = false;
}

function editSchedule(id: number) {
    const schedule = orderedSchedules.value.find((item) => item.id === id);

    if (!schedule) {
        return;
    }

    const stillBorrowed = borrowedBookIds.value.includes(schedule.bookId);

    editingId.value = schedule.id;
    bookId.value = stillBorrowed ? schedule.bookId : '';
    date.value = schedule.date;
    time.value = schedule.time;
    target.value = schedule.target;
    durationMinutes.value = schedule.durationMinutes;
    reminderMinutes.value = schedule.reminderMinutes;

    showForm.value = true;
    formError.value = stillBorrowed
        ? ''
        : 'Buku pada jadwal ini sudah dikembalikan. Pilih buku yang masih dipinjam untuk menyimpan perubahan.';
}

function openDeleteDialog(id: number) {
    if (!orderedSchedules.value.some((schedule) => schedule.id === id)) {
        return;
    }

    deleteId.value = id;
    showDeleteDialog.value = true;
}

async function confirmDelete() {
    const owner = memberId.value;
    const schedule = scheduleToDelete.value;

    if (owner === null || !schedule) {
        return;
    }

    if (scheduleBusy.value) return;
    scheduleBusy.value = true;
    try {
        await removeSchedule(schedule.id);
        if (memberId.value !== owner) return;
    } catch (cause) {
        feedback.value = cause instanceof Error ? cause.message : 'Jadwal gagal dihapus. Coba lagi.';
        showDeleteDialog.value = false;
        return;
    } finally {
        scheduleBusy.value = false;
    }

    if (editingId.value === schedule.id) {
        resetForm();
    }

    showDeleteDialog.value = false;
    deleteId.value = null;
    feedback.value = 'Jadwal membaca berhasil dihapus.';
}
</script>

<template>
    <p v-if="scheduleError" role="alert">{{ scheduleError }}</p>
    <section class="schedule-page" aria-labelledby="schedule-heading">
        <header class="schedule-header">
            <div>
                <h1 id="schedule-heading">Jadwal Membaca</h1>
                <p>Atur waktu membaca untuk buku yang sedang kamu pinjam.</p>
            </div>

            <Button
                v-if="memberId !== null && borrowedBooks.length"
                label="Buat jadwal"
                icon="pi pi-plus"
                @click="openCreate"
            />
        </header>

        <div v-if="memberId === null" class="schedule-empty">
            <i class="pi pi-calendar schedule-empty-icon" aria-hidden="true"></i>
            <h2>Masuk untuk melihat jadwal</h2>
            <RouterLink :to="{ name: 'member-login' }" class="p-button">Masuk</RouterLink>
        </div>

        <template v-else>
            <Message v-if="feedback" severity="success" :closable="false" role="status">
                {{ feedback }}
            </Message>

            <div class="schedule-actions" role="group" aria-label="Tampilan jadwal">
                <Button type="button" label="Mingguan" :aria-pressed="scheduleView === 'week'" :outlined="scheduleView !== 'week'" @click="scheduleView = 'week'" />
                <Button type="button" label="Daftar" :aria-pressed="scheduleView === 'list'" :outlined="scheduleView !== 'list'" @click="scheduleView = 'list'" />
            </div>

            <ReadingWeekScheduler v-if="scheduleView === 'week'" v-model="selectedDate" :schedules="orderedSchedules" />

            <h2 v-if="scheduleView === 'week'" class="text-xl font-semibold" aria-live="polite">{{ formatDate(selectedDate) }}</h2>

            <div v-if="!visibleSchedules.length" class="schedule-empty">
                <i class="pi pi-calendar schedule-empty-icon" aria-hidden="true"></i>
                <h2>{{ orderedSchedules.length ? 'Tidak ada sesi pada tanggal ini' : 'Belum ada jadwal membaca' }}</h2>
                <p v-if="!borrowedBooks.length">Pinjam buku dari katalog untuk mulai membuat jadwal.</p>
                <RouterLink v-if="!borrowedBooks.length" :to="{ name: 'catalog' }" class="p-button">Buka katalog</RouterLink>
            </div>

            <template v-else>
                <Message v-if="!borrowedBooks.length" severity="info" :closable="false">
                    Pinjam buku untuk membuat jadwal baru.
                    <RouterLink :to="{ name: 'catalog' }" class="underline">Buka katalog</RouterLink>
                </Message>

                <ul class="schedule-list" aria-label="Daftar jadwal membaca">
                    <li v-for="schedule in visibleSchedules" :key="schedule.id" class="schedule-item">
                        <div class="schedule-date" aria-hidden="true">
                            <strong>{{ dayFormatter.format(new Date(schedule.date + 'T00:00:00')) }}</strong>
                            <span>{{ monthFormatter.format(new Date(schedule.date + 'T00:00:00')) }}</span>
                        </div>

                        <div class="schedule-details">
                            <h2>{{ bookTitle(schedule.bookId) }}</h2>
                            <p class="schedule-meta">
                                <time :datetime="schedule.date + 'T' + schedule.time">
                                    {{ formatDate(schedule.date) }} · {{ schedule.time }}
                                </time>
                                <span>{{ schedule.durationMinutes }} menit</span>
                            </p>
                            <p v-if="schedule.target">{{ schedule.target }}</p>
                            <p v-if="schedule.reminderMinutes !== null" class="schedule-reminder">
                                <i class="pi pi-bell" aria-hidden="true"></i>
                                {{ schedule.reminderMinutes }} menit sebelum sesi
                            </p>
                        </div>

                        <div class="schedule-actions">
                            <Button
                                label="Ubah"
                                severity="secondary"
                                outlined
                                :disabled="!borrowedBooks.length"
                                :aria-label="'Ubah jadwal ' + bookTitle(schedule.bookId)"
                                @click="editSchedule(schedule.id)"
                            />
                            <Button
                                label="Hapus"
                                severity="danger"
                                text
                                :aria-label="'Hapus jadwal ' + bookTitle(schedule.bookId)"
                                @click="openDeleteDialog(schedule.id)"
                            />
                        </div>
                    </li>
                </ul>
            </template>

            <Dialog
                v-model:visible="showForm"
                modal
                :header="editingId === null ? 'Buat jadwal membaca' : 'Ubah jadwal membaca'"
                :style="{ width: 'min(42rem, calc(100vw - 2rem))' }"
                @hide="resetForm"
            >
                <form id="reading-schedule-form" class="schedule-form" novalidate @submit.prevent="saveSchedule">
                    <Message v-if="formError" severity="error" :closable="false" role="alert">
                        {{ formError }}
                    </Message>

                    <div class="schedule-field">
                        <label for="schedule-book">Buku</label>
                        <Select
                            v-model="bookId"
                            input-id="schedule-book"
                            :options="borrowedBooks"
                            option-label="title"
                            option-value="id"
                            placeholder="Pilih buku pinjaman"
                            class="w-full"
                        />
                    </div>

                    <fieldset class="schedule-fieldset">
                        <legend>Waktu membaca</legend>
                        <div class="schedule-fields">
                            <div class="schedule-field">
                                <label for="schedule-date">Tanggal</label>
                                <InputText id="schedule-date" v-model="date" type="date" required />
                            </div>
                            <div class="schedule-field">
                                <label for="schedule-time">Jam</label>
                                <InputText id="schedule-time" v-model="time" type="time" required />
                            </div>
                        </div>
                    </fieldset>

                    <div class="schedule-fields">
                        <div class="schedule-field">
                            <label for="reading-duration">Durasi (menit)</label>
                            <InputNumber input-id="reading-duration" v-model="durationMinutes" :min="1" :max="480" :use-grouping="false" fluid />
                        </div>
                        <div class="schedule-field">
                            <label for="reading-reminder">Pengingat</label>
                            <Select
                                v-model="reminderMinutes"
                                input-id="reading-reminder"
                                :options="reminderOptions"
                                option-label="label"
                                option-value="minutes"
                                placeholder="Tanpa pengingat"
                                class="w-full"
                            />
                        </div>
                    </div>

                    <div class="schedule-field">
                        <label for="schedule-target">Target membaca <span>(opsional)</span></label>
                        <InputText id="schedule-target" v-model="target" maxlength="150" placeholder="Misalnya, baca Bab 2" />
                    </div>
                </form>

                <template #footer>
                    <Button type="button" label="Batal" severity="secondary" outlined @click="cancelEdit" />
                    <Button
                        type="submit"
                        form="reading-schedule-form"
                        :label="editingId === null ? 'Simpan jadwal' : 'Simpan perubahan'"
                    />
                </template>
            </Dialog>

            <Dialog
                v-model:visible="showDeleteDialog"
                modal
                header="Hapus jadwal membaca?"
                :style="{ width: 'min(28rem, calc(100vw - 2rem))' }"
            >
                <p v-if="scheduleToDelete">
                    Hapus jadwal <strong>{{ bookTitle(scheduleToDelete.bookId) }}</strong>
                    pada {{ formatDate(scheduleToDelete.date) }} pukul {{ scheduleToDelete.time }}?
                    Pengingat untuk sesi ini juga akan dibatalkan.
                </p>

                <template #footer>
                    <Button type="button" label="Batal" severity="secondary" outlined autofocus @click="showDeleteDialog = false" />
                    <Button type="button" label="Hapus jadwal" severity="danger" :disabled="!scheduleToDelete" @click="confirmDelete" />
                </template>
            </Dialog>
        </template>
    </section>
</template>

<style scoped>
.schedule-page {
    display: grid;
    gap: 1.5rem;
}

.schedule-header,
.schedule-actions {
    display: flex;
    align-items: center;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: .75rem;
}

.schedule-header h1 {
    margin: 0;
    font-size: clamp(1.6rem, 3vw, 2.25rem);
    font-weight: 650;
}

.schedule-header p {
    margin: .5rem 0 0;
    color: var(--text-color-secondary);
}

.schedule-list {
    display: grid;
    gap: .75rem;
    list-style: none;
    margin: 0;
    padding: 0;
}

.schedule-item,
.schedule-empty {
    background: var(--surface-card);
    border: 1px solid var(--surface-border);
    border-radius: var(--content-border-radius, .75rem);
    padding: clamp(1rem, 2.5vw, 1.5rem);
}

.schedule-item {
    display: flex;
    flex-wrap: wrap;
    align-items: flex-start;
    gap: 1rem;
}

.schedule-date,
.schedule-empty-icon {
    display: grid;
    place-content: center;
    text-align: center;
    background: var(--surface-hover);
    border-radius: .65rem;
    min-inline-size: 3.5rem;
    min-block-size: 3.5rem;
    font-variant-numeric: tabular-nums;
}

.schedule-date strong { font-size: 1.4rem; }
.schedule-date span { color: var(--text-color-secondary); }
.schedule-details { flex: 1 1 15rem; min-inline-size: 0; overflow-wrap: anywhere; }
.schedule-details h2 { margin: 0; font-size: 1.1rem; font-weight: 650; }
.schedule-details p { margin: .4rem 0 0; }
.schedule-meta { display: flex; gap: .35rem 1rem; flex-wrap: wrap; font-variant-numeric: tabular-nums; }
.schedule-meta,
.schedule-reminder,
.schedule-field label span { color: var(--text-color-secondary); }
.schedule-reminder i { margin-inline-end: .3rem; }

.schedule-empty {
    display: grid;
    justify-items: center;
    gap: .9rem;
    text-align: center;
    padding-block: clamp(2rem, 6vw, 4rem);
}

.schedule-empty h2 { margin: 0; font-size: 1.2rem; }
.schedule-empty p { margin: 0; color: var(--text-color-secondary); }
.schedule-empty-icon { font-size: 1.25rem; }
.schedule-form { display: grid; gap: 1.25rem; }
.schedule-fields { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: .75rem; }
.schedule-field { display: grid; gap: .4rem; min-inline-size: 0; }
.schedule-field :deep(.p-inputtext) { width: 100%; min-inline-size: 0; }
.schedule-fieldset { min-inline-size: 0; border: 0; padding: 0; margin: 0; }
.schedule-fieldset legend { margin-block-end: .65rem; padding: 0; font-weight: 650; }

@media (max-width: 36rem) {
    .schedule-fields { grid-template-columns: minmax(0, 1fr); }
    .schedule-actions { flex-basis: 100%; justify-content: flex-start; }
    .schedule-details { flex-basis: 8rem; }
}
</style>
