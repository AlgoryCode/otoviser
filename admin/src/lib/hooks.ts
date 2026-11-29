import { useCallback, useEffect, useState } from "react";
import { fileUrl } from "./api";

/** Loads data and reloads it on demand; errors are kept as text. */
export function useLoad<T>(load: () => Promise<T>, deps: unknown[]) {
  const [data, setData] = useState<T | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  // eslint-disable-next-line react-hooks/exhaustive-deps
  const run = useCallback(load, deps);
  const reload = useCallback(async () => {
    setLoading(true);
    try {
      setData(await run());
      setError(null);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setLoading(false);
    }
  }, [run]);
  useEffect(() => {
    void reload();
  }, [reload]);
  return { data, error, loading, reload, setData };
}

/** A protected file as an object URL, freed when the component goes away. */
export function useFile(path: string | null) {
  const [file, setFile] = useState<{ url: string; type: string } | null>(null);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    if (!path) return;
    let url: string | null = null;
    let alive = true;
    fileUrl(path)
      .then((f) => {
        url = f.url;
        if (alive) setFile(f);
        else URL.revokeObjectURL(f.url);
      })
      .catch((e) => alive && setError((e as Error).message));
    return () => {
      alive = false;
      if (url) URL.revokeObjectURL(url);
      setFile(null);
    };
  }, [path]);
  return { file, error };
}
