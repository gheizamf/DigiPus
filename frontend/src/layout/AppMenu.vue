<script setup lang="ts">
import { computed } from 'vue';
import { useDemoAuth } from '@/composables/useDemoAuth';
import AppMenuItem from './AppMenuItem.vue';

interface SidebarLink {
    label: string;
    icon: string;
    to: string;
}

interface SidebarGroup {
    label: string;
    items: SidebarLink[];
}

const { signedIn, isStaff } = useDemoAuth();

const publicLinks: SidebarLink[] = [
    {
        label: 'Beranda',
        icon: 'pi pi-fw pi-home',
        to: '/'
    },
    {
        label: 'Katalog Buku',
        icon: 'pi pi-fw pi-book',
        to: '/katalog'
    }
];

const memberLinks: SidebarLink[] = [
    { label: 'Profil Akun', icon: 'pi pi-fw pi-user', to: '/akun-saya' },
    { label: 'Notifikasi', icon: 'pi pi-fw pi-bell', to: '/notifikasi' },
    {
        label: 'Rak Saya',
        icon: 'pi pi-fw pi-bookmark',
        to: '/rak-saya'
    },
    {
        label: 'Antrean Saya',
        icon: 'pi pi-fw pi-list',
        to: '/antrean-saya'
    },
    {
        label: 'Jadwal Membaca',
        icon: 'pi pi-fw pi-calendar',
        to: '/jadwal-membaca'
    }
];

const staffLinks: SidebarLink[] = [
    {
        label: 'Dashboard Petugas',
        icon: 'pi pi-fw pi-chart-bar',
        to: '/petugas'
    },
    {
        label: 'Kelola Koleksi',
        icon: 'pi pi-fw pi-briefcase',
        to: '/petugas/koleksi'
    },
    {
        label: 'Kebijakan Peminjaman',
        icon: 'pi pi-fw pi-cog',
        to: '/petugas/kebijakan-peminjaman'
    }
];

const role = computed(() => {
    if (signedIn.value) {
        return 'member';
    }

    return isStaff.value ? 'staff' : 'visitor';
});

const model = computed<SidebarGroup[]>(() => {
    if (role.value === 'staff') {
        return [
            { label: 'Petugas', items: staffLinks }
        ];
    }

    const groups: SidebarGroup[] = [
        { label: 'Perpustakaan', items: publicLinks }
    ];

    if (role.value === 'member') {
        groups.push({ label: 'Akun Saya', items: memberLinks });
    }

    return groups;
});

</script>

<template>
    <nav aria-label="Navigasi DigiPus">
        <ul :key="role" class="layout-menu">
            <AppMenuItem
                v-for="(group, index) in model"
                :key="group.label"
                :item="group"
                :index="index"
            />
        </ul>

    </nav>
</template>
