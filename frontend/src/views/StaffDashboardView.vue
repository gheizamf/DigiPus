<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue';
import Chart from 'primevue/chart';
import Column from 'primevue/column';
import DataTable from 'primevue/datatable';
import Tag from 'primevue/tag';
import InputText from 'primevue/inputtext';
import Select from 'primevue/select';
import SelectButton from 'primevue/selectbutton';
import { useLayout } from '@/layout/composables/layout';
import { RouterLink } from 'vue-router';
import Button from 'primevue/button';
import Card from 'primevue/card';
import Message from 'primevue/message';
import ProgressBar from 'primevue/progressbar';
import Skeleton from 'primevue/skeleton';
import { ApiError, fetchStaffDashboard, fetchStaffLoans, type StaffLoansPage, type StaffRecentLoan, type StaffSummary } from '@/service/digipusApi';

const summary = ref<StaffSummary>();
const updatedAt = ref<Date>();
const error = ref('');
const loading = ref(false);
const period = ref(7);
const periods = [{ label: '7 hari', value: 7 }, { label: '30 hari', value: 30 }];
const displayedPeriod = ref(7);
const statusFilter = ref('');
const search = ref('');
const appliedSearch = ref('');
const loanPage = ref(0);
const loanResult = ref<StaffLoansPage>();
const loanLoading = ref(false);
const loanError = ref('');
const filters = [
    { label: 'Semua status', value: '' }, { label: 'Aktif', value: 'ACTIVE' },
    { label: 'Dikembalikan', value: 'RETURNED' }, { label: 'Kedaluwarsa', value: 'EXPIRED' }
];
let summaryRequest: AbortController | undefined;
let loanRequest: AbortController | undefined;
const { layoutConfig, isDarkTheme } = useLayout();
const chartColors = ref({ primary: '', returned: '', text: '', border: '' });
const statusLabels: Record<StaffRecentLoan['status'], { label: string; severity: 'success' | 'info' | 'warn' }> = {
    ACTIVE: { label: 'Aktif', severity: 'info' },
    RETURNED: { label: 'Dikembalikan', severity: 'success' },
    EXPIRED: { label: 'Kedaluwarsa', severity: 'warn' }
};
const shortDate = new Intl.DateTimeFormat('id-ID', { day: 'numeric', month: 'short', timeZone: 'UTC' });
const formatDay = (value: string) => shortDate.format(new Date(value + 'T00:00:00Z'));

function readChartColors() {
    const styles = getComputedStyle(document.documentElement);
    chartColors.value = {
        primary: styles.getPropertyValue('--primary-color').trim(),
        returned: styles.getPropertyValue('--p-blue-400').trim() || '#60a5fa',
        text: styles.getPropertyValue('--text-color-secondary').trim(),
        border: styles.getPropertyValue('--surface-border').trim()
    };
}

const activity = computed(() => summary.value?.activity ?? []);
const queueActivity = computed(() => activity.value.some((day) => day.joined || day.ready));
const weekdays = ['Sen', 'Sel', 'Rab', 'Kam', 'Jum', 'Sab', 'Min'];
const queueWeekdays = computed(() => {
    const bins = weekdays.map((label) => ({ label, joined: 0, ready: 0 }));
    for (const day of activity.value) {
        const index = (new Date(day.date + 'T00:00:00Z').getUTCDay() + 6) % 7;
        bins[index].joined += day.joined;
        bins[index].ready += day.ready;
    }
    return bins;
});
const queueChartData = computed(() => ({
    labels: weekdays,
    datasets: [
        { label: 'Masuk antrean', data: queueWeekdays.value.map((day) => day.joined), borderColor: chartColors.value.primary,
            backgroundColor: chartColors.value.primary, pointStyle: 'circle', fill: false },
        { label: 'Giliran tersedia', data: queueWeekdays.value.map((day) => day.ready), borderColor: chartColors.value.returned,
            backgroundColor: chartColors.value.returned, borderDash: [5, 4], pointStyle: 'rect', fill: false }
    ]
}));

const palette = computed(() => [chartColors.value.primary || '#059669', chartColors.value.returned,
    '#f59e0b', '#8b5cf6', '#ec4899', '#64748b']);
const topTitles = computed(() => {
    const groups = new Map<string, { title: string; counts: Map<string, number>; total: number }>();
    for (const point of summary.value?.topTitles ?? []) {
        let entry = groups.get(point.bookId);
        if (!entry) {
            entry = { title: point.title, counts: new Map(), total: 0 };
            groups.set(point.bookId, entry);
        }
        entry.counts.set(point.date, point.total);
        entry.total += point.total;
    }
    return Array.from(groups, ([id, entry]) => ({ id, ...entry }));
});
const trendData = computed(() => ({
    labels: activity.value.map((day) => formatDay(day.date)),
    datasets: topTitles.value.map((title, index) => ({
        label: title.title,
        data: activity.value.map((day) => title.counts.get(day.date) ?? 0),
        borderColor: palette.value[index],
        backgroundColor: palette.value[index],
        borderDash: index === 0 ? [] : index === 1 ? [6, 3] : [2, 3],
        pointStyle: index === 0 ? 'circle' : index === 1 ? 'rect' : 'triangle',
        pointRadius: 2,
        tension: 0,
        fill: false
    }))
}));
const categoryShares = computed(() => summary.value?.categories ?? []);
const pieData = computed(() => ({
    labels: categoryShares.value.map((item) => item.category),
    datasets: [{ data: categoryShares.value.map((item) => item.total),
        backgroundColor: palette.value, borderColor: chartColors.value.border }]
}));
const hasActivity = computed(() => activity.value.some((day) => day.borrowed || day.returned));
const chartData = computed(() => ({
    labels: activity.value.map((day) => formatDay(day.date)),
    datasets: [
        { label: 'Dipinjam', data: activity.value.map((day) => day.borrowed), borderColor: chartColors.value.primary, backgroundColor: chartColors.value.primary, pointRadius: 2, fill: false },
        { label: 'Dikembalikan', data: activity.value.map((day) => day.returned), borderColor: chartColors.value.returned, backgroundColor: chartColors.value.returned, borderDash: [5, 4], pointStyle: 'rect', pointRadius: 2, fill: false }
    ]
}));
const radialOptions = computed(() => ({
    maintainAspectRatio: false,
    animation: false as const,
    plugins: { legend: { position: 'bottom' as const, labels: { color: chartColors.value.text, usePointStyle: true } } }
}));
const radarOptions = computed(() => ({
    ...radialOptions.value,
    scales: { r: { beginAtZero: true, pointLabels: { color: chartColors.value.text },
        angleLines: { color: chartColors.value.border }, grid: { color: chartColors.value.border },
        ticks: { precision: 0, color: chartColors.value.text, showLabelBackdrop: false } } }
}));
const chartOptions = computed(() => ({
    maintainAspectRatio: false,
    animation: false as const,
    plugins: { legend: { position: 'bottom' as const, labels: { color: chartColors.value.text } } },
    scales: {
        x: { grid: { display: false }, ticks: { color: chartColors.value.text } },
        y: { beginAtZero: true, grid: { color: chartColors.value.border },
            ticks: { precision: 0, color: chartColors.value.text } }
    }
}));
const number = new Intl.NumberFormat('id-ID');
const dateTime = new Intl.DateTimeFormat('id-ID', { dateStyle: 'medium', timeStyle: 'short' });

const metrics = [
    { key: 'titles', label: 'Judul koleksi', icon: 'pi pi-book' },
    { key: 'copies', label: 'Jumlah eksemplar', icon: 'pi pi-copy' },
    { key: 'activeLoans', label: 'Pinjaman aktif', icon: 'pi pi-bookmark' },
    { key: 'queueEntries', label: 'Antrean dan giliran aktif', icon: 'pi pi-list' }
] as const;

const withCover = computed(() => summary.value ? summary.value.titles - summary.value.missingCovers : 0);
const coverPercent = computed(() => {
    const titles = summary.value?.titles ?? 0;
    return titles > 0 ? Math.round(withCover.value / titles * 100) : 0;
});

async function load() {
    summaryRequest?.abort();
    const current = new AbortController();
    summaryRequest = current;
    const days = period.value;
    loading.value = true;
    error.value = '';
    try {
        const data = await fetchStaffDashboard(days, current.signal);
        if (current.signal.aborted) return;
        summary.value = data;
        displayedPeriod.value = days;
        updatedAt.value = new Date();
    } catch (cause) {
        if (current.signal.aborted) return;
        if (cause instanceof ApiError && (cause.status === 401 || cause.status === 403)) {
            summary.value = undefined;
            updatedAt.value = undefined;
            error.value = 'Sesi petugas tidak dapat digunakan. Masuk kembali sebagai petugas.';
        } else {
            error.value = cause instanceof Error ? cause.message : 'Ringkasan gagal dimuat.';
        }
    } finally {
        if (!current.signal.aborted) loading.value = false;
    }
}

async function loadLoans() {
    loanRequest?.abort();
    const current = new AbortController();
    loanRequest = current;
    loanLoading.value = true;
    loanError.value = '';
    try {
        const data = await fetchStaffLoans(appliedSearch.value, statusFilter.value, loanPage.value, current.signal);
        if (current.signal.aborted) return;
        loanResult.value = data;
    } catch (cause) {
        if (current.signal.aborted) return;
        loanResult.value = undefined;
        loanError.value = cause instanceof Error ? cause.message : 'Daftar pinjaman gagal dimuat.';
    } finally {
        if (!current.signal.aborted) loanLoading.value = false;
    }
}

function applyLoanFilters() {
    appliedSearch.value = search.value.trim();
    loanPage.value = 0;
    loanResult.value = undefined;
    void loadLoans();
}

function resetLoanFilters() {
    search.value = '';
    statusFilter.value = '';
    applyLoanFilters();
}

function changeLoanPage(event: { page: number }) {
    loanPage.value = event.page;
    void loadLoans();
}

function reloadDashboard() {
    void load();
    void loadLoans();
}

watch([() => layoutConfig.primary, () => layoutConfig.surface, isDarkTheme], readChartColors, { flush: 'post' });
onMounted(() => {
    readChartColors();
    reloadDashboard();
    window.addEventListener('focus', reloadDashboard);
});
watch(period, () => { void load(); });
onUnmounted(() => {
    window.removeEventListener('focus', reloadDashboard);
    summaryRequest?.abort();
    loanRequest?.abort();
});
</script>

<template>
    <section class="staff-dashboard" aria-labelledby="staff-dashboard-heading">
        <header class="dashboard-header">
            <div>
                <h1 id="staff-dashboard-heading" class="m-0 text-3xl font-semibold">Dashboard Petugas</h1>
                <p class="dashboard-muted mt-2 mb-0">Pantau koleksi, pinjaman aktif, dan antrean DigiPus.</p>
            </div>
            <Button type="button" label="Muat ulang" icon="pi pi-refresh" outlined
                    :loading="loading" :disabled="loading" @click="reloadDashboard" />
        </header>

        <Message v-if="error" severity="error" :closable="false">
            {{ error }}
            <template v-if="summary"> Angka di bawah berasal dari pemuatan terakhir.</template>
        </Message>

        <section aria-labelledby="overview-heading" :aria-busy="loading">
            <div class="dashboard-section-header">
                <h2 id="overview-heading" class="m-0 text-xl font-semibold">Ringkasan perpustakaan</h2>
                <p v-if="updatedAt" class="dashboard-muted m-0 text-sm" role="status">
                    Diperbarui <time :datetime="updatedAt.toISOString()">{{ dateTime.format(updatedAt) }}</time>
                </p>
            </div>

            <template v-if="loading && !summary">
                <p class="sr-only" role="status">Memuat ringkasan perpustakaan.</p>
                <div class="metric-grid" aria-hidden="true">
                    <Card v-for="metric in metrics" :key="metric.key">
                        <template #content>
                            <Skeleton width="7rem" height="1rem" class="mb-4" />
                            <Skeleton width="4rem" height="2rem" />
                        </template>
                    </Card>
                </div>
            </template>

            <div v-else-if="summary" class="metric-grid">
                <Card v-for="metric in metrics" :key="metric.key">
                    <template #content>
                        <div class="metric-heading">
                            <h3 class="m-0 text-base font-medium">{{ metric.label }}</h3>
                            <i :class="metric.icon" class="metric-icon" aria-hidden="true"></i>
                        </div>
                        <p class="metric-number">{{ number.format(summary[metric.key]) }}</p>
                    </template>
                </Card>
            </div>
        </section>

        <section class="dashboard-section-header" aria-labelledby="activity-filter-heading">
            <h2 id="activity-filter-heading" class="m-0 text-xl font-semibold">Aktivitas perpustakaan</h2>
            <SelectButton v-model="period" :options="periods" option-label="label" option-value="value"
                :allow-empty="false" aria-label="Periode grafik" />
        </section>

        <Card v-if="summary" class="dashboard-data">
            <template #title><h3 class="m-0 text-xl font-semibold">Peminjaman dan pengembalian</h3></template>
            <template #content>
                <p class="dashboard-muted">{{ displayedPeriod }} hari terakhir, termasuk hari ini (WIB).</p>
                <Chart v-if="hasActivity" type="line" :data="chartData" :options="chartOptions"
                    :canvas-props="{ role: 'img', 'aria-label': 'Grafik jumlah peminjaman dan pengembalian buku per hari' }"
                    class="activity-chart" />
                <p v-else class="dashboard-muted">Belum ada peminjaman atau pengembalian dalam periode ini.</p>
                <details v-if="activity.length" class="mt-4">
                    <summary class="cursor-pointer underline">Lihat angka harian</summary>
                    <table class="activity-table mt-3">
                        <caption class="sr-only">Aktivitas peminjaman harian (WIB)</caption>
                        <thead><tr><th scope="col">Tanggal</th><th scope="col">Dipinjam</th><th scope="col">Dikembalikan</th></tr></thead>
                        <tbody>
                            <tr v-for="day in activity" :key="day.date">
                                <th scope="row"><time :datetime="day.date">{{ formatDay(day.date) }}</time></th>
                                <td>{{ number.format(day.borrowed) }}</td>
                                <td>{{ number.format(day.returned) }}</td>
                            </tr>
                        </tbody>
                    </table>
                </details>
            </template>
        </Card>

        <div v-if="summary" class="dashboard-panels">
            <Card class="dashboard-data">
                <template #title><h3 class="m-0 text-xl font-semibold">Tren judul terpopuler</h3></template>
                <template #content>
                    <p class="dashboard-muted">Tiga judul dengan pinjaman terbanyak dalam {{ displayedPeriod }} hari terakhir.</p>
                    <Chart v-if="topTitles.length" type="line" :data="trendData" :options="chartOptions"
                        :canvas-props="{ role: 'img', 'aria-label': 'Tren jumlah pinjaman harian untuk tiga judul terpopuler' }"
                        class="activity-chart" />
                    <p v-else class="dashboard-muted">Belum ada peminjaman dalam periode ini.</p>
                    <details v-if="topTitles.length" class="mt-4">
                        <summary class="cursor-pointer underline">Lihat tren harian per judul</summary>
                        <div class="loan-table-region" role="region" aria-label="Angka tren harian" tabindex="0">
                            <table class="activity-table mt-3">
                                <caption class="sr-only">Jumlah pinjaman per hari dan per judul</caption>
                                <thead><tr><th scope="col">Tanggal</th><th v-for="title in topTitles" :key="title.id" scope="col">{{ title.title }}</th></tr></thead>
                                <tbody>
                                    <tr v-for="day in activity" :key="day.date">
                                        <th scope="row"><time :datetime="day.date">{{ formatDay(day.date) }}</time></th>
                                        <td v-for="title in topTitles" :key="title.id">{{ number.format(title.counts.get(day.date) ?? 0) }}</td>
                                    </tr>
                                </tbody>
                            </table>
                        </div>
                    </details>
                </template>
            </Card>

            <Card class="dashboard-data">
                <template #title><h3 class="m-0 text-xl font-semibold">Peminjaman per kategori</h3></template>
                <template #content>
                    <p class="dashboard-muted">Proporsi transaksi pinjam dalam {{ displayedPeriod }} hari terakhir.</p>
                    <Chart v-if="categoryShares.length" type="pie" :data="pieData" :options="radialOptions"
                        :canvas-props="{ role: 'img', 'aria-label': 'Proporsi peminjaman tiap kategori buku' }" class="activity-chart" />
                    <p v-else class="dashboard-muted">Belum ada transaksi untuk dibandingkan.</p>
                    <details v-if="categoryShares.length" class="mt-4">
                        <summary class="cursor-pointer underline">Lihat jumlah transaksi per kategori</summary>
                        <table class="activity-table mt-3">
                            <caption class="sr-only">Transaksi per kategori</caption>
                            <thead><tr><th scope="col">Kategori</th><th scope="col">Pinjaman</th></tr></thead>
                            <tbody><tr v-for="(item, index) in categoryShares" :key="index">
                                <th scope="row">{{ item.category }}</th><td>{{ number.format(item.total) }}</td>
                            </tr></tbody>
                        </table>
                    </details>
                </template>
            </Card>
        </div>

        <Card v-if="summary" class="dashboard-data">
            <template #title><h3 class="m-0 text-xl font-semibold">Pola antrean menurut hari</h3></template>
            <template #content>
                <p class="dashboard-muted">Total per hari dalam minggu selama {{ displayedPeriod }} hari terakhir (WIB). Data masuk antrean dicatat sejak fitur antrean historis dipasang.</p>
                <Chart v-if="queueActivity" type="radar" :data="queueChartData" :options="radarOptions"
                    :canvas-props="{ role: 'img', 'aria-label': 'Total masuk antrean dan giliran tersedia menurut hari dalam minggu' }"
                    class="activity-chart" />
                <p v-else class="dashboard-muted">Belum ada aktivitas antrean yang tercatat dalam periode ini.</p>
                <details class="mt-4">
                    <summary class="cursor-pointer underline">Lihat angka antrean harian</summary>
                    <table class="activity-table mt-3">
                        <caption class="sr-only">Aktivitas antrean per hari (WIB)</caption>
                        <thead><tr><th scope="col">Hari</th><th scope="col">Masuk antrean</th><th scope="col">Giliran tersedia</th></tr></thead>
                        <tbody><tr v-for="day in queueWeekdays" :key="day.label">
                            <th scope="row">{{ day.label }}</th>
                            <td>{{ number.format(day.joined) }}</td><td>{{ number.format(day.ready) }}</td>
                        </tr></tbody>
                    </table>
                </details>
            </template>
        </Card>

        <Card class="dashboard-data">
            <template #title><h2 id="recent-loans-heading" class="m-0 text-xl font-semibold">Daftar pinjaman</h2></template>
            <template #content>
                <form class="loan-filters" @submit.prevent="applyLoanFilters">
                    <div class="grid gap-2">
                        <label for="staff-loan-search">Judul atau nama anggota</label>
                        <InputText id="staff-loan-search" v-model="search" type="search" maxlength="120" fluid />
                    </div>
                    <div class="grid gap-2">
                        <label for="staff-loan-status">Status</label>
                        <Select input-id="staff-loan-status" v-model="statusFilter" :options="filters"
                            option-label="label" option-value="value" fluid @change="applyLoanFilters" />
                    </div>
                    <Button type="submit" label="Cari" icon="pi pi-search" />
                    <Button v-if="search || statusFilter || appliedSearch" type="button" label="Reset" severity="secondary" text
                        @click="resetLoanFilters" />
                </form>
                <Message v-if="loanError" severity="error" :closable="false">
                    {{ loanError }} <Button type="button" label="Coba lagi" size="small" text @click="loadLoans" />
                </Message>
                <p v-else-if="loanResult" class="dashboard-muted my-3" role="status">{{ number.format(loanResult.total) }} pinjaman</p>
                <div v-if="!loanError" class="loan-table-region" role="region" aria-labelledby="recent-loans-heading" tabindex="0">
                    <DataTable :value="loanResult?.items ?? []" data-key="id" lazy :loading="loanLoading"
                        :paginator="(loanResult?.total ?? 0) > (loanResult?.size ?? 10)"
                        :first="loanPage * (loanResult?.size ?? 10)" :rows="loanResult?.size ?? 10"
                        :total-records="loanResult?.total ?? 0" :table-style="{ minWidth: '40rem' }"
                        :table-props="{ 'aria-labelledby': 'recent-loans-heading' }" @page="changeLoanPage">
                        <template #empty>{{ loanLoading ? 'Memuat pinjaman…' : 'Tidak ada pinjaman yang cocok.' }}</template>
                        <Column field="title" header="Judul" />
                        <Column field="memberName" header="Anggota" />
                        <Column field="startedAt" header="Dipinjam">
                            <template #body="{ data }">
                                <time :datetime="data.startedAt">{{ dateTime.format(new Date(data.startedAt)) }}</time>
                            </template>
                        </Column>
                        <Column field="dueAt" header="Jatuh tempo">
                            <template #body="{ data }">
                                <time :datetime="data.dueAt">{{ dateTime.format(new Date(data.dueAt)) }}</time>
                            </template>
                        </Column>
                        <Column field="status" header="Status">
                            <template #body="{ data }: { data: StaffRecentLoan }">
                                <Tag :value="statusLabels[data.status].label" :severity="statusLabels[data.status].severity" />
                            </template>
                        </Column>
                    </DataTable>
                </div>
            </template>
        </Card>

        <div class="dashboard-panels">
            <Card v-if="summary">
                <template #title>
                    <h2 class="m-0 text-xl font-semibold">Cover koleksi</h2>
                </template>
                <template #content>
                    <template v-if="summary.titles > 0">
                        <p class="m-0">
                            <strong>{{ number.format(withCover) }} dari {{ number.format(summary.titles) }} judul</strong>
                            sudah memiliki cover.
                        </p>
                        <ProgressBar :value="coverPercent" :show-value="false" class="my-3"
                                     aria-label="Persentase judul dengan cover" />
                        <p class="dashboard-muted m-0">
                            <template v-if="summary.missingCovers">
                                {{ number.format(summary.missingCovers) }} judul masih perlu cover.
                            </template>
                            <template v-else>Semua judul sudah memiliki cover.</template>
                        </p>
                    </template>
                    <p v-else class="dashboard-muted m-0">
                        Koleksi masih kosong. Tambahkan buku pertama dari Kelola Koleksi.
                    </p>
                </template>
            </Card>

            <Card>
                <template #title>
                    <h2 class="m-0 text-xl font-semibold">Tindakan petugas</h2>
                </template>
                <template #content>
                    <nav class="dashboard-actions" aria-label="Tindakan petugas">
                        <RouterLink :to="{ name: 'staff-collection' }" class="dashboard-action">
                            <i class="pi pi-book metric-icon" aria-hidden="true"></i>
                            <span><strong>Kelola Koleksi</strong><small>Tambah buku, unggah PDF, dan ganti cover.</small></span>
                            <i class="pi pi-angle-right" aria-hidden="true"></i>
                        </RouterLink>
                        <RouterLink :to="{ name: 'borrowing-policy' }" class="dashboard-action">
                            <i class="pi pi-cog metric-icon" aria-hidden="true"></i>
                            <span><strong>Kebijakan Peminjaman</strong><small>Atur durasi dan batas pinjaman anggota.</small></span>
                            <i class="pi pi-angle-right" aria-hidden="true"></i>
                        </RouterLink>
                    </nav>
                </template>
            </Card>
        </div>
    </section>
</template>

<style scoped>
.staff-dashboard { display: grid; gap: 1.5rem; }
.dashboard-header, .dashboard-section-header {
    display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: .75rem 1rem;
}
.dashboard-section-header { margin-block-end: .875rem; }
.dashboard-muted { color: var(--text-color-secondary); }
.metric-grid, .dashboard-panels {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(100%, 13rem), 1fr));
    gap: 1rem;
}
.dashboard-panels { grid-template-columns: repeat(auto-fit, minmax(min(100%, 21rem), 1fr)); }
.metric-heading { display: flex; align-items: center; justify-content: space-between; gap: .75rem; }
.metric-icon {
    display: grid; place-items: center; flex: none; inline-size: 2.25rem; block-size: 2.25rem;
    color: var(--primary-color); background: var(--surface-hover); border-radius: .5rem;
}
.metric-number { margin: .5rem 0 0; font-size: 1.875rem; font-weight: 600; font-variant-numeric: tabular-nums; }
.dashboard-data { min-width: 0; }
.activity-chart { height: clamp(14rem, 35vw, 21rem); }
.activity-table { width: 100%; border-collapse: collapse; text-align: start; }
.activity-table :is(th, td) { overflow-wrap: anywhere; padding: .5rem; text-align: start; border-block-end: 1px solid var(--surface-border); }
.loan-table-region { max-width: 100%; overflow-x: auto; }
.loan-filters { display: flex; flex-wrap: wrap; align-items: end; gap: .75rem; }
.loan-filters > div { flex: 1 1 12rem; min-width: 0; }
.dashboard-actions { display: grid; gap: .5rem; }
.dashboard-action { display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; gap: .75rem; padding: .625rem; border: 1px solid var(--surface-border); border-radius: .5rem; color: var(--text-color); }
.dashboard-action:hover { background: var(--surface-hover); }
.dashboard-action small { display: block; color: var(--text-color-secondary); }
</style>
