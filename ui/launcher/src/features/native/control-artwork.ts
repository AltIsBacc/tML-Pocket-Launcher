import { useEffect, useState } from 'react';
import { nativeRequest } from '../../native/bridge';
import type { NativeSnapshot } from '../../native/models';

export type ControlArtworkMap = Record<string, string>;
const empty: ControlArtworkMap = {};
let cache: { key: string; request: Promise<ControlArtworkMap>; textures?: ControlArtworkMap } | undefined;

function preload(key: string, svg: boolean) {
  if (cache?.key === key) return cache.request;
  const request = nativeRequest<ControlArtworkMap>('controls.art', { style: svg ? 'svg' : '' }).then(async (textures) => {
    await Promise.all(Array.from(new Set(Object.values(textures)), async (src) => {
      const image = new Image();
      image.src = src;
      await image.decode().catch(() => {});
    }));
    if (cache?.request === request) cache.textures = textures;
    return textures;
  });
  cache = { key, request };
  void request.catch(() => {
    if (cache?.request === request) cache = undefined;
  });
  return request;
}

export function useControlArtwork(snapshot: NativeSnapshot | null, profile?: { InterfaceLayout?: { Style?: string } }) {
  const svg = profile?.InterfaceLayout?.Style === 'svg';
  const key = profile && snapshot && JSON.stringify([
    snapshot.activeInstance, snapshot.packageRevision, snapshot.terrariaSource, snapshot.tml,
    snapshot.ready, snapshot.storageGranted, svg,
  ]);
  const [loaded, setLoaded] = useState<{ key: string; textures: ControlArtworkMap }>();
  useEffect(() => {
    if (!key) return;
    let active = true;
    void preload(key, svg).then((textures) => {
      if (active) setLoaded({ key, textures });
    }, () => {
      if (active) setLoaded({ key, textures: empty });
    });
    return () => { active = false; };
  }, [key, svg]);
  if (loaded && loaded.key === key) return loaded.textures;
  return cache && cache.key === key ? cache.textures : undefined;
}
