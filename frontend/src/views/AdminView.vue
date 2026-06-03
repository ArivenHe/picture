<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  deleteAdminImage,
  deleteAdminImages,
  downloadAdminImagesArchive,
  fetchAdminImages,
  fetchVoucherDisplaySetting,
  formatFileSize,
  resolveImageUrl,
  updateVoucherDisplaySetting
} from '../api/image'

const ADMIN_PASSWORD_KEY = 'picture-bed-admin-password'

const images = ref([])
const loading = ref(false)
const keyword = ref('')
const adminPassword = ref(sessionStorage.getItem(ADMIN_PASSWORD_KEY) || '')
const passwordInput = ref('')
const voucherDisplayEnabled = ref(true)
const switchingVoucherDisplay = ref(false)
const loggingIn = ref(false)
const authenticated = ref(!!adminPassword.value)
const deletingId = ref(null)
const deletingBatch = ref(false)
const downloadingArchive = ref(false)
const selectedIds = ref([])

const filteredImages = computed(() => {
  const normalizedKeyword = keyword.value.trim().toLowerCase()
  if (!normalizedKeyword) {
    return images.value
  }

  return images.value.filter((item) => {
    return [
      item.studentId,
      item.originalFilename,
      item.voucherCode,
      item.accessUrl
    ].some((field) => String(field || '').toLowerCase().includes(normalizedKeyword))
  })
})

const filteredIds = computed(() => filteredImages.value.map((item) => item.id))
const allFilteredSelected = computed(() => {
  return filteredIds.value.length > 0 && filteredIds.value.every((id) => selectedIds.value.includes(id))
})
const selectedCount = computed(() => selectedIds.value.length)
const totalCount = computed(() => images.value.length)
const todayCount = computed(() => {
  const today = new Date().toLocaleDateString('zh-CN')
  return images.value.filter((item) => new Date(item.uploadedAt).toLocaleDateString('zh-CN') === today).length
})
const uniqueStudents = computed(() => new Set(images.value.map((item) => item.studentId)).size)

async function loadImages() {
  loading.value = true
  try {
    images.value = await fetchAdminImages(adminPassword.value)
    selectedIds.value = selectedIds.value.filter((id) => images.value.some((image) => image.id === id))
  } finally {
    loading.value = false
  }
}

async function loadVoucherDisplaySetting() {
  const setting = await fetchVoucherDisplaySetting(adminPassword.value)
  voucherDisplayEnabled.value = setting.enabled
}

function savePassword(password) {
  adminPassword.value = password
  sessionStorage.setItem(ADMIN_PASSWORD_KEY, password)
  authenticated.value = true
}

function clearPassword() {
  adminPassword.value = ''
  passwordInput.value = ''
  authenticated.value = false
  images.value = []
  selectedIds.value = []
  sessionStorage.removeItem(ADMIN_PASSWORD_KEY)
}

async function loginAdmin() {
  if (!passwordInput.value.trim()) {
    ElMessage.warning('请输入后台密码')
    return
  }

  loggingIn.value = true
  try {
    savePassword(passwordInput.value.trim())
    await Promise.all([loadImages(), loadVoucherDisplaySetting()])
    passwordInput.value = ''
    ElMessage.success('后台登录成功')
  } catch (error) {
    clearPassword()
    ElMessage.error(error.response?.data?.message || '后台密码错误')
  } finally {
    loggingIn.value = false
  }
}

function toggleSelect(id) {
  if (selectedIds.value.includes(id)) {
    selectedIds.value = selectedIds.value.filter((item) => item !== id)
    return
  }

  selectedIds.value = [...selectedIds.value, id]
}

function toggleSelectAllFiltered() {
  if (allFilteredSelected.value) {
    selectedIds.value = selectedIds.value.filter((id) => !filteredIds.value.includes(id))
    return
  }

  selectedIds.value = Array.from(new Set([...selectedIds.value, ...filteredIds.value]))
}

async function copyText(value, message) {
  if (!value) {
    return
  }

  try {
    await navigator.clipboard.writeText(value)
    ElMessage.success(message)
  } catch (error) {
    ElMessage.error('复制失败，请手动复制')
  }
}

async function toggleVoucherDisplay() {
  switchingVoucherDisplay.value = true
  try {
    const setting = await updateVoucherDisplaySetting(adminPassword.value, !voucherDisplayEnabled.value)
    voucherDisplayEnabled.value = setting.enabled
    ElMessage.success(setting.enabled ? '已开启上传凭证展示' : '已关闭上传凭证展示')
  } catch (error) {
    if (error.response?.status === 401) {
      clearPassword()
    }
    ElMessage.error(error.response?.data?.message || '凭证开关更新失败')
  } finally {
    switchingVoucherDisplay.value = false
  }
}

async function confirmDeletion(message) {
  try {
    await ElMessageBox.confirm(message, '删除确认', {
      type: 'warning',
      confirmButtonText: '确认删除',
      cancelButtonText: '取消'
    })
    return true
  } catch {
    return false
  }
}

async function deleteImage(item) {
  const confirmed = await confirmDeletion(
    `确认删除图片“${item.originalFilename}”吗？删除后图片文件和记录都会被移除。`
  )
  if (!confirmed) {
    return
  }

  deletingId.value = item.id
  try {
    await deleteAdminImage(adminPassword.value, item.id)
    images.value = images.value.filter((image) => image.id !== item.id)
    selectedIds.value = selectedIds.value.filter((id) => id !== item.id)
    ElMessage.success('图片已删除')
  } catch (error) {
    if (error.response?.status === 401) {
      clearPassword()
    }
    ElMessage.error(error.response?.data?.message || '删除失败，请稍后重试')
  } finally {
    deletingId.value = null
  }
}

async function deleteSelectedImages() {
  if (!selectedIds.value.length) {
    ElMessage.warning('请先选择要删除的图片')
    return
  }

  const confirmed = await confirmDeletion(
    `确认批量删除已选中的 ${selectedIds.value.length} 张图片吗？删除后将无法恢复。`
  )
  if (!confirmed) {
    return
  }

  deletingBatch.value = true
  try {
    const result = await deleteAdminImages(adminPassword.value, selectedIds.value)
    images.value = images.value.filter((image) => !selectedIds.value.includes(image.id))
    selectedIds.value = []
    ElMessage.success(`已删除 ${result.deletedCount} 张图片`)
  } catch (error) {
    if (error.response?.status === 401) {
      clearPassword()
    }
    ElMessage.error(error.response?.data?.message || '批量删除失败')
  } finally {
    deletingBatch.value = false
  }
}

async function downloadArchive() {
  if (!filteredImages.value.length) {
    ElMessage.warning('当前没有可打包的图片')
    return
  }

  downloadingArchive.value = true
  try {
    const blob = await downloadAdminImagesArchive(
      adminPassword.value,
      filteredImages.value.map((item) => item.id)
    )

    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `picture-bed-${Date.now()}.zip`
    document.body.appendChild(link)
    link.click()
    link.remove()
    URL.revokeObjectURL(url)
    ElMessage.success('压缩包开始下载')
  } catch (error) {
    if (error.response?.status === 401) {
      clearPassword()
    }
    ElMessage.error(error.response?.data?.message || '压缩包下载失败')
  } finally {
    downloadingArchive.value = false
  }
}

function logoutAdmin() {
  clearPassword()
  ElMessage.success('已退出后台')
}

onMounted(async () => {
  if (!adminPassword.value) {
    return
  }

  try {
    await Promise.all([loadImages(), loadVoucherDisplaySetting()])
  } catch (error) {
    clearPassword()
    ElMessage.error(error.response?.data?.message || '后台登录已失效，请重新输入密码')
  }
})
</script>

<template>
  <div class="gallery-shell admin-shell">
    <section v-if="!authenticated" class="glass-card admin-login-card admin-login-polish">
      <p class="eyebrow">Admin Only</p>
      <h1>后台入口</h1>
      <p class="hero-desc">后台不在前台展示。请通过专用 URL 访问，并输入密码后进入管理台。</p>
      <div class="admin-login-tips">
        <span>密码保护</span>
        <span>可删图</span>
        <span>可打包下载</span>
      </div>
      <div class="admin-login-form">
        <el-input
          v-model="passwordInput"
          type="password"
          show-password
          placeholder="请输入后台密码"
          @keyup.enter="loginAdmin"
        />
        <el-button type="primary" :loading="loggingIn" @click="loginAdmin">进入后台</el-button>
      </div>
    </section>

    <template v-else>
      <section class="gallery-hero admin-hero admin-hero-polish">
        <div>
          <p class="eyebrow">Admin Console</p>
          <h1>活动上传后台</h1>
          <p>集中处理上传核验、删除图片、批量清理和压缩包导出，适合活动结束后的统一归档。</p>
          <div class="gallery-stats">
            <div class="gallery-stat">
              <span>总上传数</span>
              <strong>{{ totalCount }}</strong>
            </div>
            <div class="gallery-stat">
              <span>今日上传</span>
              <strong>{{ todayCount }}</strong>
            </div>
            <div class="gallery-stat">
              <span>参与学号数</span>
              <strong>{{ uniqueStudents }}</strong>
            </div>
          </div>
        </div>
        <div class="admin-hero-actions">
          <RouterLink class="hero-link secondary-link" to="/gallery">查看图片墙</RouterLink>
          <el-button class="logout-button" @click="logoutAdmin">退出后台</el-button>
        </div>
      </section>

      <section class="glass-card admin-toolbar admin-toolbar-polish">
        <div class="section-head">
          <div>
            <h2>记录检索</h2>
            <p>支持按学号、文件名、上传凭证或图片 URL 搜索，并对筛选结果执行批量操作。</p>
          </div>
          <div class="admin-toolbar-actions">
            <el-button :loading="downloadingArchive" @click="downloadArchive">
              下载当前筛选压缩包
            </el-button>
            <div class="toggle-card">
              <span>上传成功凭证展示</span>
              <el-button
                :type="voucherDisplayEnabled ? 'danger' : 'primary'"
                :loading="switchingVoucherDisplay"
                @click="toggleVoucherDisplay"
              >
                {{ voucherDisplayEnabled ? '关闭凭证展示' : '开启凭证展示' }}
              </el-button>
            </div>
          </div>
        </div>

        <div class="admin-filter-row">
          <el-input
            v-model="keyword"
            placeholder="输入学号 / 凭证 / 文件名 / URL"
            clearable
          />
          <div class="admin-selection-panel">
            <el-button @click="toggleSelectAllFiltered">
              {{ allFilteredSelected ? '取消全选当前筛选' : '全选当前筛选' }}
            </el-button>
            <div class="selection-pill">已选 {{ selectedCount }} 张</div>
            <el-button
              type="danger"
              :disabled="!selectedCount"
              :loading="deletingBatch"
              @click="deleteSelectedImages"
            >
              批量删除
            </el-button>
          </div>
        </div>
      </section>

      <section class="glass-card admin-table-card admin-table-polish">
        <div class="section-head">
          <div>
            <h2>上传记录</h2>
            <p>当前筛选到 {{ filteredImages.length }} 条记录，可逐条删除，也可先勾选后批量删除。</p>
          </div>
        </div>

        <el-skeleton :rows="8" animated v-if="loading" />

        <div v-else-if="filteredImages.length" class="admin-list">
          <article
            v-for="item in filteredImages"
            :key="item.id"
            class="admin-item"
            :class="{ 'selected-admin-item': selectedIds.includes(item.id) }"
          >
            <div class="admin-select-box">
              <el-checkbox
                :model-value="selectedIds.includes(item.id)"
                @change="toggleSelect(item.id)"
              >
                选中
              </el-checkbox>
            </div>
            <img :src="resolveImageUrl(item.imageUrl)" :alt="item.originalFilename" loading="lazy" />
            <div class="admin-item-main">
              <div class="admin-title-row">
                <h3>{{ item.originalFilename }}</h3>
                <span class="admin-voucher">{{ item.voucherCode }}</span>
              </div>
              <div class="admin-meta-grid">
                <p><span>学号</span><strong>{{ item.studentId }}</strong></p>
                <p><span>时间</span><strong>{{ new Date(item.uploadedAt).toLocaleString('zh-CN') }}</strong></p>
                <p><span>大小</span><strong>{{ formatFileSize(item.fileSize) }}</strong></p>
                <p><span>链接</span><strong class="truncate-text">{{ item.accessUrl }}</strong></p>
              </div>
              <div class="admin-actions">
                <a class="hero-link secondary-link result-link" :href="item.accessUrl" target="_blank" rel="noreferrer">查看图片</a>
                <el-button @click="copyText(item.voucherCode, '上传凭证已复制')">复制凭证</el-button>
                <el-button type="primary" @click="copyText(item.accessUrl, '图片 URL 已复制')">复制 URL</el-button>
                <el-button
                  type="danger"
                  :loading="deletingId === item.id"
                  @click="deleteImage(item)"
                >
                  删除图片
                </el-button>
              </div>
            </div>
          </article>
        </div>

        <el-empty v-else description="没有匹配到上传记录" />
      </section>
    </template>
  </div>
</template>
