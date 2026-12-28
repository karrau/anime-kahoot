interface YouTubePlayerEvent {
  target: YouTubePlayer
  data: number
}

interface YouTubePlayer {
  playVideo(): void
  pauseVideo(): void
  seekTo(seconds: number, allowSeekAhead: boolean): void
  destroy(): void
}

interface YouTubeApi {
  Player: new (
    element: HTMLElement,
    options: {
      width: number
      height: number
      videoId: string
      playerVars: { autoplay: number; playsinline: number; controls: number }
      events: {
        onReady: (event: YouTubePlayerEvent) => void
        onStateChange: (event: YouTubePlayerEvent) => void
        onAutoplayBlocked: () => void
      }
    },
  ) => YouTubePlayer
  PlayerState: { PLAYING: number }
}

declare global {
  interface Window {
    YT?: YouTubeApi
    onYouTubeIframeAPIReady?: () => void
  }
}

let player: YouTubePlayer | null = null
let apiReady: Promise<void> | null = null
let setupVersion = 0

function loadYouTubeApi(): Promise<void> {
  if (window.YT) return Promise.resolve()
  if (apiReady) return apiReady

  apiReady = new Promise((resolve, reject) => {
    const previousCallback = window.onYouTubeIframeAPIReady
    window.onYouTubeIframeAPIReady = () => {
      previousCallback?.()
      resolve()
    }

    let script = document.querySelector<HTMLScriptElement>('script[data-youtube-iframe-api]')
    if (!script) {
      script = document.createElement('script')
      script.src = 'https://www.youtube.com/iframe_api'
      script.dataset.youtubeIframeApi = 'true'
      script.onerror = () => reject(new Error('YouTube player API laadimine ebaõnnestus'))
      document.head.appendChild(script)
    }
  })

  return apiReady
}

function getVideoId(value: string): string {
  const trimmed = value.trim()
  if (!trimmed.includes('/') && !trimmed.includes('?')) return trimmed

  try {
    const url = new URL(trimmed.startsWith('http') ? trimmed : `https://${trimmed}`)
    if (url.hostname === 'youtu.be') return url.pathname.slice(1)
    if (url.pathname === '/watch') return url.searchParams.get('v') ?? ''
    const match = url.pathname.match(/^\/(?:embed|shorts)\/([^/?]+)/)
    return match?.[1] ?? ''
  } catch {
    return ''
  }
}

export function stopYouTube() {
  setupVersion++
  player?.destroy()
  player = null
}

export async function setupYouTube(openingUrl: string) {
  stopYouTube()
  const version = setupVersion
  const videoId = getVideoId(openingUrl)
  const startButton = document.querySelector<HTMLButtonElement>('#start-btn')
  const restartButton = document.querySelector<HTMLButtonElement>('#restart-btn')
  const resumeButton = document.querySelector<HTMLButtonElement>('#resume-btn')
  const pauseButton = document.querySelector<HTMLButtonElement>('#pause-btn')
  const playerElement = document.querySelector<HTMLElement>('#player')

  if (!videoId || !playerElement || !startButton || !restartButton || !resumeButton || !pauseButton) return

  startButton.hidden = false
  startButton.disabled = true
  startButton.textContent = 'Laen muusikat…'

  startButton.onclick = () => player?.playVideo()
  restartButton.onclick = () => {
    player?.seekTo(0, true)
    player?.playVideo()
  }
  resumeButton.onclick = () => player?.playVideo()
  pauseButton.onclick = () => player?.pauseVideo()

  try {
    await loadYouTubeApi()
    if (version !== setupVersion || !playerElement.isConnected || !window.YT) return
    const youtube = window.YT

    player = new youtube.Player(playerElement, {
      width: 200,
      height: 200,
      videoId,
      playerVars: { autoplay: 1, playsinline: 1, controls: 0 },
      events: {
        onReady: (event) => {
          if (version !== setupVersion) return
          startButton.disabled = false
          startButton.textContent = '▶ Alusta muusikat'
          event.target.playVideo()
        },
        onStateChange: (event) => {
          if (version === setupVersion && event.data === youtube.PlayerState.PLAYING) {
            startButton.hidden = true
          }
        },
        onAutoplayBlocked: () => {
          if (version === setupVersion) {
            startButton.hidden = false
            startButton.disabled = false
            startButton.textContent = '▶ Alusta muusikat'
          }
        },
      },
    })
  } catch {
    if (version === setupVersion) {
      startButton.disabled = true
      startButton.textContent = 'Muusika laadimine ebaõnnestus'
    }
  }
}
