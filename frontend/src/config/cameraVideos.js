const MEDIA = '/media'

export const MIXED_TEST_VIDEO = `${MEDIA}/mixed-test.mp4`

export const DEFAULT_VIDEO = MIXED_TEST_VIDEO

export const CAMERA_VIDEOS = {
  'CAM-01': MIXED_TEST_VIDEO,
  'CAM-02': MIXED_TEST_VIDEO,
  'CAM-03': MIXED_TEST_VIDEO,
}

export const CLASSROOM_VIDEOS = {}

export function videoForFeed(feed) {
  if (!feed) return DEFAULT_VIDEO
  const camera = CAMERA_VIDEOS[feed.cameraId]
  if (camera !== undefined) return camera
  const classroom = CLASSROOM_VIDEOS[feed.classroomName]
  if (classroom !== undefined) return classroom
  return DEFAULT_VIDEO
}
