<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { fetchImages, resolveImageUrl } from '../api/image'

const images = ref([])
const loading = ref(false)

const galleryTitle = computed(() => `全站图片墙 · ${images.value.length} 张图片`)
const latestImage = computed(() => images.value[0])

async function loadImages() {
  loading.value = true
  try {
    images.value = await fetchImages()
  } catch (error) {
    ElMessage.error(error.response?.data?.message || '图片墙加载失败')
  } finally {
    loading.value = false
  }
}

onMounted(loadImages)
</script>

<template>
  <div class="gallery-shell">
    <section class="gallery-hero">
      <div>
        <p class="eyebrow">Image Wall</p>
        <h1>{{ galleryTitle }}</h1>
        <p>一整页大图展示全部图片，适合做活动展示墙、班级作品墙或者校园图库。</p>
        <div class="gallery-stats">
          <div class="gallery-stat">
            <span>总图片数</span>
            <strong>{{ images.length }}</strong>
          </div>
          <div class="gallery-stat">
            <span>最新上传学号</span>
            <strong>{{ latestImage?.studentId || '暂无' }}</strong>
          </div>
        </div>
      </div>
      <RouterLink class="hero-link secondary-link" to="/">返回上传页</RouterLink>
    </section>

    <el-skeleton :rows="8" animated v-if="loading" />

    <section v-else-if="images.length" class="wall-grid">
      <article
        v-for="item in images"
        :key="item.id"
        class="wall-card"
      >
        <img :src="resolveImageUrl(item.imageUrl)" :alt="item.originalFilename" loading="lazy" />
        <div class="wall-overlay">
          <h2>{{ item.originalFilename }}</h2>
          <p>学号：{{ item.studentId }}</p>
          <span>{{ new Date(item.uploadedAt).toLocaleString('zh-CN') }}</span>
        </div>
      </article>
    </section>

    <el-empty v-else description="图片墙暂时还是空的" />
  </div>
</template>
