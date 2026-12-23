import { computed, ref, watch } from 'vue';
import { useDemoAuth } from '@/composables/useDemoAuth';
import { fetchBook, libraryRequest, rememberBookForLibrary } from '@/service/digipusApi';
import { books } from '@/data/books';

export function useSavedBooks() {
    const { memberId } = useDemoAuth();
    const savedIds = ref<string[]>([]);
    const savedLoaded = ref(false);
    const savedError = ref('');
    const busy = ref(false);
    const savedBooks = computed(() => books.filter((book) => savedIds.value.includes(book.id)));

    watch(memberId, async (owner, _, onCleanup) => {
        savedIds.value = [];
        savedLoaded.value = false;
        savedError.value = '';
        if (!owner) return;
        let current = true;
        onCleanup(() => { current = false; });
        try {
            const ids = await libraryRequest<string[]>('/api/member/saved');
            if (!current) return;
            savedIds.value = ids;
            savedLoaded.value = true;
            await Promise.allSettled(ids.filter((id) => !books.some((book) => book.id === id))
                .map(async (id) => rememberBookForLibrary(await fetchBook(id))));
        } catch {
            if (current) savedError.value = 'Buku tersimpan gagal dimuat. Muat ulang halaman.';
        }
    }, { immediate: true });

    async function toggleSaved(bookId: string): Promise<boolean | null> {
        const owner = memberId.value;
        if (!owner || !savedLoaded.value || busy.value) return null;
        busy.value = true;
        savedError.value = '';
        const saving = !savedIds.value.includes(bookId);
        try {
            await libraryRequest<void>('/api/member/saved/' + encodeURIComponent(bookId), saving ? 'PUT' : 'DELETE');
            if (owner !== memberId.value) return null;
            savedIds.value = saving ? [...savedIds.value, bookId] : savedIds.value.filter((id) => id !== bookId);
            return saving;
        } catch {
            if (owner === memberId.value) savedError.value = 'Perubahan buku tersimpan gagal. Coba lagi.';
            return null;
        } finally {
            busy.value = false;
        }
    }
    return { savedIds, savedBooks, savedLoaded, savedError, toggleSaved };
}
