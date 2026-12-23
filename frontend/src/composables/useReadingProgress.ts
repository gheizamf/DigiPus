import { computed, ref, watch } from 'vue';
import { useDemoAuth } from '@/composables/useDemoAuth';
import { libraryRequest } from '@/service/digipusApi';

interface Position { bookId: string; page: number; total: number; updatedAt: string }

export function useReadingProgress() {
    const { memberId } = useDemoAuth();
    const positions = ref<Record<string, Omit<Position, 'updatedAt'> & { updatedAt: number }>>({});
    const progress = computed(() => positions.value);
    watch(memberId, async (owner, _, onCleanup) => {
        positions.value = {};
        if (!owner) return;
        let current = true;
        onCleanup(() => { current = false; });
        try {
            const result = await libraryRequest<Position[]>('/api/member/progress');
            if (current) positions.value = { ...Object.fromEntries(result.map((item) => [item.bookId, { ...item, updatedAt: Date.parse(item.updatedAt) }])), ...positions.value };
        } catch {
            // Reader tetap dapat membuka halaman pertama jika progres belum tersedia.
        }
    }, { immediate: true });

    async function setPage(bookId: string, page: number, total: number) {
        const owner = memberId.value;
        if (!owner || page < 1 || page > total) return;
        await libraryRequest<void>('/api/member/progress/' + encodeURIComponent(bookId), 'PUT', { page });
        if (owner === memberId.value) {
            positions.value[bookId] = { bookId, page, total, updatedAt: Date.now() };
        }
    }
    return { progress, setPage };
}
