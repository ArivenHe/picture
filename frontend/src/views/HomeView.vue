<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { UploadFilled } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import {
  fetchImages,
  fetchPublicVoucherDisplaySetting,
  formatFileSize,
  resolveImageUrl,
  uploadImage
} from '../api/image'

const images = ref([])
const loading = ref(false)
const submitting = ref(false)
const dialogVisible = ref(false)
const studentId = ref('')
const selectedFile = ref(null)
const previewUrl = ref('')
const uploadRef = ref(null)
const uploadedRecord = ref(null)
const viewportWidth = ref(typeof window === 'undefined' ? 1024 : window.innerWidth)
const voucherDisplayEnabled = ref(true)

const totalCount = computed(() => images.value.length)
const latestStudentId = computed(() => images.value[0]?.studentId || '暂无')
const isMobile = computed(() => viewportWidth.value <= 640)
const dialogWidth = computed(() => (isMobile.value ? '94%' : '520px'))
const uploadedUrl = computed(() => uploadedRecord.value?.accessUrl || '')
const shouldShowVoucher = computed(() => voucherDisplayEnabled.value && !!uploadedRecord.value)

async function loadImages() {
  loading.value = true
  try {
    images.value = await fetchImages()
  } catch (error) {
    ElMessage.error(error.response?.data?.message || '图片列表加载失败')
  } finally {
    loading.value = false
  }
}

async function loadVoucherDisplaySetting() {
  try {
    const setting = await fetchPublicVoucherDisplaySetting()
    voucherDisplayEnabled.value = setting.enabled
  } catch (error) {
    voucherDisplayEnabled.value = true
  }
}

function handleFileChange(uploadFile) {
  if (!uploadFile?.raw) {
    return
  }

  if (previewUrl.value) {
    URL.revokeObjectURL(previewUrl.value)
  }

  uploadedRecord.value = null
  selectedFile.value = uploadFile.raw
  previewUrl.value = URL.createObjectURL(uploadFile.raw)
  studentId.value = ''
  dialogVisible.value = true
}

function resetSelection() {
  if (previewUrl.value) {
    URL.revokeObjectURL(previewUrl.value)
  }
  selectedFile.value = null
  previewUrl.value = ''
  studentId.value = ''
  uploadRef.value?.clearFiles()
}

async function submitUpload() {
  if (!selectedFile.value) {
    ElMessage.warning('请先选择图片')
    return
  }

  if (!studentId.value.trim()) {
    ElMessage.warning('上传图片后必须填写学号')
    return
  }

  submitting.value = true
  try {
    const result = await uploadImage(selectedFile.value, studentId.value.trim())
    uploadedRecord.value = {
      ...result,
      accessUrl: result.accessUrl || resolveImageUrl(result.imageUrl)
    }
    ElMessage.success('上传成功')
    dialogVisible.value = false
    resetSelection()
    await loadImages()
  } catch (error) {
    ElMessage.error(error.response?.data?.message || '上传失败，请稍后再试')
  } finally {
    submitting.value = false
  }
}

function handleDialogClosed() {
  resetSelection()
}

async function copyUploadedUrl() {
  if (!uploadedUrl.value) {
    return
  }

  try {
    await navigator.clipboard.writeText(uploadedUrl.value)
    ElMessage.success('图片 URL 已复制')
  } catch (error) {
    ElMessage.error('复制失败，请手动复制')
  }
}

async function copyVoucherCode() {
  if (!uploadedRecord.value?.voucherCode) {
    return
  }

  try {
    await navigator.clipboard.writeText(uploadedRecord.value.voucherCode)
    ElMessage.success('上传凭证已复制')
  } catch (error) {
    ElMessage.error('复制失败，请手动复制')
  }
}

function updateViewport() {
  viewportWidth.value = window.innerWidth
}

onMounted(async () => {
  await Promise.all([loadImages(), loadVoucherDisplaySetting()])
})
onMounted(() => window.addEventListener('resize', updateViewport))
onBeforeUnmount(() => window.removeEventListener('resize', updateViewport))
</script>

<template>
  <div class="page-shell">
    <section class="hero-card">
      <div class="hero-copy">
        <p class="eyebrow">Campus Picture Bed</p>
        <h1>上传图片后必须填写学号，再把每一张作品展示到大图墙里。</h1>
        <p class="hero-desc">
          这套页面分成上传管理页和公开图片墙。上传流程里，用户选图后会立即弹出学号填写框，不填学号就不能提交。
        </p>
        <div class="hero-actions">
          <RouterLink class="hero-link primary-link" to="/gallery">查看大图墙</RouterLink>
          <span class="hero-tip">当前已收录 {{ totalCount }} 张图片</span>
        </div>
      </div>
      <div class="stat-panel">
        <div class="stat-box">
          <span>图片总数</span>
          <strong>{{ totalCount }}</strong>
        </div>
        <div class="stat-box">
          <span>最新学号</span>
          <strong>{{ latestStudentId }}</strong>
        </div>
      </div>
    </section>

    <section class="content-grid">
      <div class="upload-card glass-card">
        <div class="section-head">
          <div>
            <h2>上传入口</h2>
            <p>选择图片后会强制弹出学号录入框。</p>
          </div>
        </div>

        <div v-if="shouldShowVoucher" class="result-box">
          <div class="result-head">
            <p class="result-label">上传凭证</p>
            <span class="result-badge">活动完成确认</span>
          </div>
          <div class="voucher-alert">
            <strong>请立即截图保存上传凭证。</strong>
            <span>活动核验以此页面中的凭证号和上传时间为准，离开页面后请通过截图留存。</span>
          </div>

          <div class="voucher-grid">
            <div class="voucher-item emphasis-item">
              <span>上传凭证</span>
              <strong>{{ uploadedRecord.voucherCode }}</strong>
            </div>
            <div class="voucher-item">
              <span>学号</span>
              <strong>{{ uploadedRecord.studentId }}</strong>
            </div>
            <div class="voucher-item">
              <span>上传时间</span>
              <strong>{{ new Date(uploadedRecord.uploadedAt).toLocaleString('zh-CN') }}</strong>
            </div>
            <div class="voucher-item">
              <span>文件大小</span>
              <strong>{{ formatFileSize(uploadedRecord.fileSize) }}</strong>
            </div>
          </div>
          <p class="result-subtitle">图片访问 URL</p>
          <el-input :model-value="uploadedUrl" readonly />
          <div class="result-actions">
            <a class="hero-link secondary-link result-link" :href="uploadedUrl" target="_blank" rel="noreferrer">打开图片</a>
            <el-button @click="copyVoucherCode">复制凭证</el-button>
            <el-button type="primary" @click="copyUploadedUrl">复制 URL</el-button>
          </div>
        </div>

        <div v-else-if="uploadedRecord" class="result-box simple-result-box">
          <div class="result-head">
            <p class="result-label">上传结果</p>
            <span class="result-badge neutral-badge">凭证展示已关闭</span>
          </div>
          <p class="result-subtitle">图片访问 URL</p>
          <el-input :model-value="uploadedUrl" readonly />
          <div class="result-actions">
            <a class="hero-link secondary-link result-link" :href="uploadedUrl" target="_blank" rel="noreferrer">打开图片</a>
            <el-button type="primary" @click="copyUploadedUrl">复制 URL</el-button>
          </div>
        </div>

        <el-upload
          ref="uploadRef"
          drag
          action="#"
          :show-file-list="false"
          :auto-upload="false"
          :limit="1"
          :on-change="handleFileChange"
          accept="image/*"
          class="upload-dropzone"
        >
          <div class="upload-inner">
            <el-icon size="34"><UploadFilled /></el-icon>
            <p>拖拽图片到这里，或点击上传</p>
            <span>支持 JPG / PNG / GIF / WEBP / BMP</span>
          </div>
        </el-upload>
      </div>

      <div class="list-card glass-card">
        <div class="section-head">
          <div>
            <h2>最新图片</h2>
            <p>上传成功后会自动刷新。</p>
          </div>
        </div>

        <el-skeleton :rows="6" animated v-if="loading" />

        <div v-else-if="images.length" class="mini-list">
          <article v-for="item in images.slice(0, 6)" :key="item.id" class="mini-item">
            <img :src="resolveImageUrl(item.imageUrl)" :alt="item.originalFilename" loading="lazy" />
            <div class="mini-meta">
              <h3>{{ item.originalFilename }}</h3>
              <p>学号：{{ item.studentId }}</p>
              <span>{{ new Date(item.uploadedAt).toLocaleString('zh-CN') }}</span>
            </div>
          </article>
        </div>

        <el-empty v-else description="还没有图片，先上传一张试试" />
      </div>
    </section>

    <el-dialog
      v-model="dialogVisible"
      title="填写学号后提交"
      :width="dialogWidth"
      :fullscreen="isMobile"
      top="4vh"
      @closed="handleDialogClosed"
    >
      <div class="dialog-body">
        <img v-if="previewUrl" :src="previewUrl" alt="预览图" class="dialog-preview" />
        <el-input
          v-model="studentId"
          placeholder="请输入学号"
          maxlength="64"
          clearable
        />
      </div>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitUpload">确认上传</el-button>
      </template>
    </el-dialog>
  </div>
</template>
