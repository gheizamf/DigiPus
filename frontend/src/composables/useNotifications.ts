import { computed, ref, watch } from 'vue';
import type { RouteLocationRaw } from 'vue-router';
import { useDemoAuth } from '@/composables/useDemoAuth';
import { libraryRequest } from '@/service/digipusApi';

interface Notice {
    id: number;
    kind: 'LOAN_DUE' | 'QUEUE_READY' | 'READING_SCHEDULE';
    bookId: string;
    title: string;
    targetAt: string;
    createdAt: string;
    readAt: string | null;
}

const { memberId } = useDemoAuth();
const items = ref<Notice[]>([]);
const noticeError = ref('');
let loadId = 0;

async function reload() {
    const owner = memberId.value;
    if (!owner) return;
    const id = ++loadId;
    try {
        const data = await libraryRequest<Notice[]>('/api/member/notifications');
        if (owner === memberId.value && id === loadId) {
            items.value = data;
            noticeError.value = '';
        }
    } catch {
        if (owner === memberId.value && id === loadId) noticeError.value = 'Notifikasi gagal dimuat.';
    }
}

watch(memberId, () => {
    loadId++;
    items.value = [];
    noticeError.value = '';
    void reload();
}, { immediate: true });

const notifications = computed(() => items.value.map((item) => {
    const queue = item.kind === 'QUEUE_READY';
    const schedule = item.kind === 'READING_SCHEDULE';
    const to: RouteLocationRaw = queue ? { name: 'book-detail', params: { id: item.bookId } }
        : { name: schedule ? 'reading-schedule' : 'my-shelf' };
    return {
        key: String(item.id),
        kind: queue ? 'Antrean' : schedule ? 'Jadwal' : 'Pinjaman',
        title: queue ? 'Giliranmu meminjam ' + item.title : schedule
            ? 'Jadwal membaca ' + item.title : item.title + ' mendekati jatuh tempo',
        detail: queue ? 'Konfirmasi sebelum' : schedule ? 'Sesi dimulai' : 'Jatuh tempo',
        when: item.targetAt, createdAt: item.createdAt, read: item.readAt !== null,
        actionLabel: queue ? 'Buka detail buku' : schedule ? 'Buka jadwal' : 'Buka Rak Saya', to
    };
}));

async function markRead(key: string) {
    if (!notifications.value.some((item) => item.key === key && !item.read)) return;
    await update('/api/member/notifications/' + key + '/read');
}

async function markAllRead() {
    await update('/api/member/notifications/read');
}

async function update(path: string) {
    const owner = memberId.value;
    try {
        await libraryRequest<void>(path, 'PATCH');
        if (owner === memberId.value) await reload();
    } catch {
        if (owner === memberId.value) noticeError.value = 'Status notifikasi gagal diperbarui. Coba lagi.';
    }
}

export function useNotifications() {
    return { notifications, unreadCount: computed(() => notifications.value.filter((item) => !item.read).length),
        noticeError, reload, markRead, markAllRead };
}
