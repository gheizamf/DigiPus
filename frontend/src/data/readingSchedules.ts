import { ref, watch } from 'vue';
import { useDemoAuth } from '@/composables/useDemoAuth';
import { libraryRequest } from '@/service/digipusApi';

export interface ReadingSchedule {
    id: number;
    memberId: string;
    bookId: string;
    date: string;
    time: string;
    target: string;
    durationMinutes: number;
    reminderMinutes: number | null;
}

type ServerSchedule = Omit<ReadingSchedule, 'memberId' | 'date' | 'time'> & { startsAt: string };
const { memberId } = useDemoAuth();
export const readingSchedules = ref<ReadingSchedule[]>([]);
export const scheduleError = ref('');

function mapSchedule(item: ServerSchedule, owner: string): ReadingSchedule {
    const local = new Date(item.startsAt);
    const pad = (n: number) => String(n).padStart(2, '0');
    return {
        ...item, memberId: owner,
        date: local.getFullYear() + '-' + pad(local.getMonth() + 1) + '-' + pad(local.getDate()),
        time: pad(local.getHours()) + ':' + pad(local.getMinutes())
    };
}

watch(memberId, async (owner, _, onCleanup) => {
    readingSchedules.value = [];
    scheduleError.value = '';
    if (!owner) return;
    let current = true;
    onCleanup(() => { current = false; });
    try {
        const items = await libraryRequest<ServerSchedule[]>('/api/member/schedules');
        if (current) readingSchedules.value = items.map((item) => mapSchedule(item, owner));
    } catch {
        if (current) scheduleError.value = 'Jadwal gagal dimuat. Muat ulang halaman.';
    }
}, { immediate: true });

export async function writeSchedule(id: number | null, fields: Omit<ReadingSchedule, 'id' | 'memberId'>) {
    const owner = memberId.value;
    if (!owner) return;
    const { date, time, ...input } = fields;
    const startsAt = new Date(date + 'T' + time).toISOString();
    const inputData = { ...input, startsAt };
    let savedId: number;
    if (id === null) {
        const created = await libraryRequest<{ id: number }>('/api/member/schedules', 'POST', inputData);
        savedId = created.id;
    } else {
        await libraryRequest<void>('/api/member/schedules/' + id, 'PUT', inputData);
        savedId = id;
    }
    if (owner !== memberId.value) return;
    readingSchedules.value = [...readingSchedules.value.filter((item) => item.id !== savedId),
        mapSchedule({ ...inputData, id: savedId }, owner)];
}

export async function removeSchedule(id: number) {
    const owner = memberId.value;
    if (!owner) return;
    await libraryRequest<void>('/api/member/schedules/' + id, 'DELETE');
    if (owner === memberId.value) readingSchedules.value = readingSchedules.value.filter((item) => item.id !== id);
}
