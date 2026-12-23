<script setup lang="ts">
import { ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import Button from 'primevue/button';
import InputText from 'primevue/inputtext';
import Message from 'primevue/message';
import AuthPageShell from '@/components/AuthPageShell.vue';
import { useDemoAuth } from '@/composables/useDemoAuth';

const route = useRoute();
const router = useRouter();
const { signIn, isStaff } = useDemoAuth();

const email = ref('');
const password = ref('');
const visible = ref(false);
const busy = ref(false);
const error = ref('');

async function submit() {
    if (busy.value) return;
    error.value = '';

    const username = email.value.trim().toLowerCase();

    if (!/^[^\s@]+@[^\s@]+$/.test(username) || !password.value) {
        error.value = 'Isi email yang valid dan kata sandi.';
        return;
    }

    busy.value = true;

    try {
        const result = await signIn(username, password.value);

        if (!result.ok) {
            error.value = result.message;
            return;
        }

        password.value = '';

        if (isStaff.value) {
            await router.replace({ name: 'staff-dashboard' });
        } else if (typeof route.query.buku === 'string' && route.query.buku) {
            const action = route.query.tindakan;
            await router.replace({
                name: 'book-detail',
                params: { id: route.query.buku },
                query: action === 'simpan' || action === 'pinjam' ? { tindakan: action } : {}
            });
        } else {
            await router.replace({ name: 'catalog' });
        }
    } finally {
        busy.value = false;
    }
}
</script>

<template>
    <AuthPageShell title="Masuk ke DigiPus" icon="pi pi-sign-in">
        <template #intro><p>Gunakan akun anggota atau petugas yang terdaftar di DigiPus.</p></template>

        <form class="grid gap-4" novalidate @submit.prevent="submit">
            <div class="grid gap-1">
                <label for="login-email">Email</label>
                <InputText id="login-email" v-model="email" type="email" autocomplete="username" required />
            </div>
            <div class="grid gap-1">
                <label for="login-password">Kata sandi</label>
                <div class="flex gap-2">
                    <InputText id="login-password" v-model="password" :type="visible ? 'text' : 'password'"
                        autocomplete="current-password" required class="min-w-0 flex-1" />
                    <Button type="button" severity="secondary" outlined :icon="visible ? 'pi pi-eye-slash' : 'pi pi-eye'"
                        :aria-label="visible ? 'Sembunyikan kata sandi' : 'Tampilkan kata sandi'"
                        aria-controls="login-password" @click="visible = !visible" />
                </div>
            </div>
            <Message v-if="error" severity="error" :closable="false">{{ error }}</Message>
            <Button type="submit" label="Masuk" :loading="busy" :disabled="busy" />
        </form>
        <RouterLink :to="{ name: 'member-register' }" class="mt-5 inline-block underline">Daftar anggota</RouterLink>
    </AuthPageShell>
</template>
