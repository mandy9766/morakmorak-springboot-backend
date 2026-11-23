export {}

declare global {
  interface Window {
    kakao?: {
      maps: {
        load: (callback: () => void) => void
        LatLng: new (latitude: number, longitude: number) => unknown
        Map: new (container: HTMLElement, options: { center: unknown, level: number }) => unknown
        Marker: new (options: { position: unknown }) => unknown
        Circle: new (options: {
          center: unknown
          radius: number
          strokeWeight?: number
          strokeColor?: string
          strokeOpacity?: number
          fillColor?: string
          fillOpacity?: number
        }) => {
          setMap: (map: unknown | null) => void
          setPosition: (position: unknown) => void
          setRadius: (radius: number) => void
        }
        event: {
          addListener: (target: unknown, type: string, handler: (event: any) => void) => void
        }
        services: {
          Places: new () => {
            keywordSearch: (keyword: string, callback: (data: any[], status: string) => void) => void
          }
          Geocoder: new () => {
            coord2Address: (
              longitude: number,
              latitude: number,
              callback: (data: any[], status: string) => void
            ) => void
          }
          Status: {
            OK: string
          }
        }
      }
    }
  }
}
