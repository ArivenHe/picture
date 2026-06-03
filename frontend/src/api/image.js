import axios from 'axios'

const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || ''
})

const assetBase = import.meta.env.VITE_ASSET_BASE_URL || import.meta.env.VITE_API_BASE_URL || ''
const DEVICE_ID_KEY = 'picture-bed-device-id'

function getDeviceId() {
  const existingDeviceId = localStorage.getItem(DEVICE_ID_KEY)
  if (existingDeviceId) {
    return existingDeviceId
  }

  const newDeviceId = globalThis.crypto?.randomUUID?.() || `device-${Date.now()}-${Math.random().toString(16).slice(2)}`
  localStorage.setItem(DEVICE_ID_KEY, newDeviceId)
  return newDeviceId
}

export async function fetchImages() {
  const { data } = await apiClient.get('/api/images')
  return data
}

function buildAdminHeaders(adminPassword) {
  return {
    'X-Admin-Password': adminPassword
  }
}

export async function fetchAdminImages(adminPassword) {
  const { data } = await apiClient.get('/api/admin/images', {
    headers: buildAdminHeaders(adminPassword)
  })
  return data
}

export async function deleteAdminImage(adminPassword, id) {
  await apiClient.delete(`/api/admin/images/${id}`, {
    headers: buildAdminHeaders(adminPassword)
  })
}

export async function deleteAdminImages(adminPassword, ids) {
  const { data } = await apiClient.post('/api/admin/images/delete-batch', { ids }, {
    headers: buildAdminHeaders(adminPassword)
  })
  return data
}

export async function downloadAdminImagesArchive(adminPassword, ids) {
  const response = await apiClient.post('/api/admin/images/archive', { ids }, {
    headers: buildAdminHeaders(adminPassword),
    responseType: 'blob'
  })
  return response.data
}

export async function fetchPublicVoucherDisplaySetting() {
  const { data } = await apiClient.get('/api/settings/voucher-display')
  return data
}

export async function fetchVoucherDisplaySetting(adminPassword) {
  const { data } = await apiClient.get('/api/admin/settings/voucher-display', {
    headers: buildAdminHeaders(adminPassword)
  })
  return data
}

export async function updateVoucherDisplaySetting(adminPassword, enabled) {
  const { data } = await apiClient.patch('/api/admin/settings/voucher-display', { enabled }, {
    headers: buildAdminHeaders(adminPassword)
  })
  return data
}

export async function uploadImage(file, studentId) {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('studentId', studentId)

  const { data } = await apiClient.post('/api/images/upload', formData, {
    headers: {
      'Content-Type': 'multipart/form-data',
      'X-Device-Id': getDeviceId()
    }
  })

  return data
}

export function formatFileSize(size) {
  if (size == null || Number.isNaN(size)) {
    return '-'
  }

  if (size < 1024) {
    return `${size} B`
  }

  if (size < 1024 * 1024) {
    return `${(size / 1024).toFixed(1)} KB`
  }

  return `${(size / (1024 * 1024)).toFixed(2)} MB`
}

export function resolveImageUrl(path) {
  if (!path) {
    return ''
  }

  if (path.startsWith('http://') || path.startsWith('https://')) {
    return path
  }

  if (!assetBase) {
    return path
  }

  return `${assetBase}${path}`
}
