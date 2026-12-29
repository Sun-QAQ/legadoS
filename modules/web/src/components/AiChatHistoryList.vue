<template>
  <p v-if="showLoading" :class="emptyClass">
    {{ loadingText }}
  </p>
  <p v-else-if="!items.length" :class="emptyClass">还没有对话记录</p>
  <template v-if="!showLoading || !hideListWhileLoading">
    <div
      v-for="item in items"
      :key="item.id"
      class="history-row"
      :class="{
        selected: item.id === selectedId,
        'menu-open': openMenuId === item.id,
      }"
    >
      <button
        class="history-item"
        :disabled="disabled"
        @click="emit('select', item.id)"
      >
        <strong :title="item.title">{{ item.title }}</strong>
        <small class="history-time">{{
          formatHistoryTime(item.updatedAt)
        }}</small>
      </button>
      <el-dropdown
        trigger="click"
        placement="bottom-end"
        @command="(cmd: string) => emit('command', cmd, item)"
        @visible-change="
          (visible: boolean) => onMenuVisibleChange(item.id, visible)
        "
      >
        <button
          type="button"
          class="history-more"
          :aria-label="`更多操作：${item.title}`"
          title="更多操作"
          :disabled="disabled"
          @click.stop
        >
          <el-icon><MoreFilled /></el-icon>
        </button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="rename" :icon="EditPen">
              重命名
            </el-dropdown-item>
            <el-dropdown-item
              command="delete"
              :icon="Delete"
              class="history-delete-item"
            >
              删除
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </template>
</template>

<script setup lang="ts">
import { Delete, EditPen, MoreFilled } from '@element-plus/icons-vue'
import type { ChatHistory } from '@/api/aiChat'

const props = withDefaults(
  defineProps<{
    items: ChatHistory[]
    selectedId: string | null
    loading: boolean
    disabled: boolean
    emptyClass?: string
    loadingText?: string
    onlyEmptyLoading?: boolean
    hideListWhileLoading?: boolean
  }>(),
  {
    emptyClass: 'sidebar-empty',
    loadingText: '正在加载历史…',
    onlyEmptyLoading: true,
    hideListWhileLoading: false,
  },
)

const emit = defineEmits<{
  select: [id: string]
  command: [command: string, item: ChatHistory]
}>()

const openMenuId = ref<string | null>(null)

const showLoading = computed(() =>
  props.onlyEmptyLoading
    ? props.loading && !props.items.length
    : props.loading,
)

const onMenuVisibleChange = (id: string, visible: boolean) => {
  if (visible) openMenuId.value = id
  else if (openMenuId.value === id) openMenuId.value = null
}

const formatHistoryTime = (timestamp: number) => {
  const date = new Date(timestamp)
  if (Number.isNaN(date.getTime())) return ''
  const now = new Date()
  const sameDay =
    date.getFullYear() === now.getFullYear() &&
    date.getMonth() === now.getMonth() &&
    date.getDate() === now.getDate()
  if (sameDay) {
    return date.toLocaleTimeString('zh-CN', {
      hour: '2-digit',
      minute: '2-digit',
    })
  }
  return date.toLocaleDateString('zh-CN', {
    month: 'numeric',
    day: 'numeric',
  })
}
</script>

<style scoped>
.history-row {
  position: relative;
  display: flex;
  align-items: center;
  border-radius: var(--radius-base, 4px);
  margin-bottom: 2px;
  transition: background-color var(--transition-fast, 150ms ease);
}
.history-row:hover,
.history-row.selected,
.history-row.menu-open {
  background: var(--web-hover);
}
.history-item {
  width: 100%;
  min-width: 0;
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
  text-align: left;
  border: 0;
  background: transparent;
  border-radius: var(--radius-base, 4px);
  padding: 7px 8px;
  color: var(--web-text);
  cursor: pointer;
}
.history-item strong {
  min-width: 0;
  flex: 1;
  font-size: 13px;
  font-weight: 400;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.history-row.selected .history-item strong {
  font-weight: 600;
}
.history-time {
  flex-shrink: 0;
  color: var(--web-muted);
  font-size: 11px;
  transition: opacity var(--transition-fast, 150ms ease);
}
.history-row :deep(.el-dropdown) {
  position: absolute;
  right: 4px;
  top: 50%;
  transform: translateY(-50%);
}
.history-more {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  padding: 0;
  border: 0;
  border-radius: var(--radius-base, 4px);
  background: transparent;
  color: var(--web-muted);
  cursor: pointer;
  opacity: 0;
  pointer-events: none;
  transition:
    opacity var(--transition-fast, 150ms ease),
    background-color var(--transition-fast, 150ms ease),
    color var(--transition-fast, 150ms ease);
}
.history-row:hover .history-more,
.history-row:focus-within .history-more,
.history-row.menu-open .history-more {
  opacity: 1;
  pointer-events: auto;
}
.history-row:hover .history-time,
.history-row:focus-within .history-time,
.history-row.menu-open .history-time {
  opacity: 0;
}
.history-more:hover {
  background: var(--web-active);
  color: var(--web-text);
}
:global(.el-dropdown-menu__item.history-delete-item) {
  color: var(--el-color-danger);
}
:global(.el-dropdown-menu__item.history-delete-item:hover) {
  color: var(--el-color-danger);
}

@media (max-width: 900px) {
  .history-item {
    padding-right: 32px;
  }
  .history-more {
    opacity: 1;
    pointer-events: auto;
  }
}
</style>
