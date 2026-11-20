/**
 * Lightweight zero-dependency JPEG EXIF GPS extractor + reverse geocoder.
 * Extracts GPSLatitude / GPSLongitude from iPhone/Android JPEG files and
 * resolves them into a human-readable location name (e.g. "Kyoto, Japan").
 */

export async function extractExifGps(file: File): Promise<{ lat: number; lon: number } | null> {
  try {
    const buffer = await file.slice(0, 262144).arrayBuffer(); // Check first 256KB (JPEG + HEIC/PNG EXIF)
    const view = new DataView(buffer);
    if (view.byteLength < 16) return null;

    // Fast path for JPEG APP1 EXIF segment
    if (view.getUint16(0, false) === 0xffd8) {
      let offset = 2;
      while (offset + 4 < view.byteLength) {
        const marker = view.getUint16(offset, false);
        offset += 2;
        if (marker === 0xffe1) {
          const length = view.getUint16(offset, false);
          const exifStart = offset + 2;
          if (
            exifStart + 6 < view.byteLength &&
            view.getUint32(exifStart, false) === 0x45786966 && // "Exif"
            view.getUint16(exifStart + 4, false) === 0x0000
          ) {
            return parseTiffGps(view, exifStart + 6);
          }
          offset += length;
        } else if ((marker & 0xff00) !== 0xff00) {
          break;
        } else {
          const size = view.getUint16(offset, false);
          offset += size;
        }
      }
    }

    // Fallback scan for embedded "Exif\0\0" header (e.g. iPhone HEIC / WebP / PNG)
    const bytes = new Uint8Array(buffer);
    for (let i = 0; i < bytes.length - 14; i++) {
      if (
        bytes[i] === 0x45 && // E
        bytes[i + 1] === 0x78 && // x
        bytes[i + 2] === 0x69 && // i
        bytes[i + 3] === 0x66 && // f
        bytes[i + 4] === 0x00 &&
        bytes[i + 5] === 0x00
      ) {
        const found = parseTiffGps(view, i + 6);
        if (found) return found;
      }
    }
  } catch {
    // Ignore non-EXIF or stripped images
  }
  return null;
}

function parseTiffGps(view: DataView, tiffStart: number): { lat: number; lon: number } | null {
  if (tiffStart + 8 > view.byteLength) return null;
  const little = view.getUint16(tiffStart, false) === 0x4949;
  const firstIfdOffset = view.getUint32(tiffStart + 4, little);
  const ifd0 = tiffStart + firstIfdOffset;
  if (ifd0 + 2 > view.byteLength) return null;

  const entries = view.getUint16(ifd0, little);
  let gpsIfdPointer = 0;
  for (let i = 0; i < entries; i++) {
    const entry = ifd0 + 2 + i * 12;
    if (entry + 12 > view.byteLength) break;
    const tag = view.getUint16(entry, little);
    if (tag === 0x8825) {
      // GPSInfoIFDPointer
      gpsIfdPointer = view.getUint32(entry + 8, little);
      break;
    }
  }
  if (!gpsIfdPointer) return null;

  const gpsIfd = tiffStart + gpsIfdPointer;
  if (gpsIfd + 2 > view.byteLength) return null;
  const gpsEntries = view.getUint16(gpsIfd, little);

  let latRef = 'N';
  let lonRef = 'E';
  let latVal: number | null = null;
  let lonVal: number | null = null;

  for (let i = 0; i < gpsEntries; i++) {
    const entry = gpsIfd + 2 + i * 12;
    if (entry + 12 > view.byteLength) break;
    const tag = view.getUint16(entry, little);
    if (tag === 0x0001) {
      latRef = String.fromCharCode(view.getUint8(entry + 8));
    } else if (tag === 0x0003) {
      lonRef = String.fromCharCode(view.getUint8(entry + 8));
    } else if (tag === 0x0002) {
      const valOffset = tiffStart + view.getUint32(entry + 8, little);
      latVal = readDms(view, valOffset, little);
    } else if (tag === 0x0004) {
      const valOffset = tiffStart + view.getUint32(entry + 8, little);
      lonVal = readDms(view, valOffset, little);
    }
  }

  if (latVal === null || lonVal === null) return null;
  if (latRef === 'S') latVal = -latVal;
  if (lonRef === 'W') lonVal = -lonVal;
  if (Math.abs(latVal) > 90 || Math.abs(lonVal) > 180) return null;
  return { lat: latVal, lon: lonVal };
}

function readDms(view: DataView, offset: number, little: boolean): number | null {
  if (offset + 24 > view.byteLength) return null;
  const dNum = view.getUint32(offset, little);
  const dDen = view.getUint32(offset + 4, little);
  const mNum = view.getUint32(offset + 8, little);
  const mDen = view.getUint32(offset + 12, little);
  const sNum = view.getUint32(offset + 16, little);
  const sDen = view.getUint32(offset + 20, little);
  if (!dDen || !mDen || !sDen) return null;
  return dNum / dDen + mNum / mDen / 60 + sNum / sDen / 3600;
}

export function parseGpsString(input: string): { lat: number; lon: number } | null {
  const m = input
    .trim()
    .match(
      /^(-?\d+(?:\.\d+)?)\s*°?\s*([NSns])?\s*[,\s]+\s*(-?\d+(?:\.\d+)?)\s*°?\s*([EWew])?$/
    );
  if (!m) return null;
  let lat = Number(m[1]);
  let lon = Number(m[3]);
  if (m[2]?.toUpperCase() === 'S') lat = -Math.abs(lat);
  if (m[4]?.toUpperCase() === 'W') lon = -Math.abs(lon);
  if (Number.isNaN(lat) || Number.isNaN(lon) || Math.abs(lat) > 90 || Math.abs(lon) > 180) {
    return null;
  }
  return { lat, lon };
}

export interface LocationSuggestion {
  label: string;
  detail: string;
  lat: number;
  lon: number;
}

export async function searchLocations(query: string): Promise<LocationSuggestion[]> {
  const trimmed = query.trim();
  if (trimmed.length < 2) return [];

  // If user pasted/typed GPS coordinates, resolve them directly into a place name
  const gps = parseGpsString(trimmed);
  if (gps) {
    const place = await reverseGeocode(gps.lat, gps.lon);
    if (place) {
      return [
        {
          label: place,
          detail: `${gps.lat.toFixed(4)}, ${gps.lon.toFixed(4)}`,
          lat: gps.lat,
          lon: gps.lon,
        },
      ];
    }
    return [];
  }

  try {
    const res = await fetch(
      `https://geocoding-api.open-meteo.com/v1/search?name=${encodeURIComponent(trimmed)}&count=6&language=en&format=json`
    );
    if (!res.ok) return [];
    const data = await res.json();
    const results = Array.isArray(data.results) ? data.results : [];
    const seen = new Set<string>();
    const suggestions: LocationSuggestion[] = [];
    for (const r of results) {
      const city = r.name || '';
      const country = r.country || '';
      const label = [city, country].filter(Boolean).join(', ');
      if (!label || seen.has(label.toLowerCase())) continue;
      seen.add(label.toLowerCase());
      suggestions.push({
        label,
        detail: [r.admin1, r.country].filter(Boolean).join(' · '),
        lat: Number(r.latitude) || 0,
        lon: Number(r.longitude) || 0,
      });
    }
    return suggestions;
  } catch {
    return [];
  }
}

export async function reverseGeocode(lat: number, lon: number): Promise<string> {
  try {
    const res = await fetch(
      `https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=${lat}&longitude=${lon}&localityLanguage=en`
    );
    if (!res.ok) return '';
    const data = await res.json();
    const parts = [
      data.locality || data.city || data.principalSubdivision,
      data.countryName,
    ].filter(Boolean);
    // Deduplicate (e.g. "Singapore, Singapore" -> "Singapore")
    const unique = Array.from(new Set(parts));
    return unique.join(', ');
  } catch {
    return '';
  }
}
