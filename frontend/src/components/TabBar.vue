<template>
  <nav class="tabbar" aria-label="메뉴">
    <RouterLink to="/">
      <svg viewBox="0 0 24 24"><path d="M4 11 12 4l8 7v8a1 1 0 0 1-1 1h-4v-6H9v6H5a1 1 0 0 1-1-1z" /></svg>홈
    </RouterLink>
    <RouterLink to="/posts">
      <svg viewBox="0 0 24 24"><path d="M20 12a7 7 0 0 1-7 7H4l2-3a7 7 0 1 1 14-4z" /></svg>수다방
    </RouterLink>
    <RouterLink to="/calendar">
      <svg viewBox="0 0 24 24"><path d="M5 6h14a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1zM4 11h16M8 4v4M16 4v4" /></svg>캘린더
    </RouterLink>
    <RouterLink to="/my">
      <svg viewBox="0 0 24 24"><path d="M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM5 20a7 7 0 0 1 14 0" /></svg>마이
    </RouterLink>
  </nav>
</template>
