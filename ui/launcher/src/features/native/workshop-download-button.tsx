import { Button, Icon } from '../../components/ui';
import { useTranslation } from '../../i18n';
import { useLauncher } from '../../state/launcher';
import { useDownloads } from './download-state';

export function WorkshopDownloadButton({ id, title, appId, compact, disabled, expectedMod, version }: {
  id: string; title: string; appId: number; compact?: boolean; disabled?: boolean; expectedMod?: string; version?: string;
}) {
  const { t } = useTranslation();
  const { nativeState } = useLauncher();
  const downloads = useDownloads();
  const task = downloads.tasks.find((entry) => {
    const params = entry.params as { appId?: number; id?: string } | undefined;
    return entry.method === 'workshop.download' && params?.appId === appId && params.id === id &&
      (entry.status === 'queued' || entry.status === 'running');
  });
  const text = version ? t('更新至 {version}', { version }) : t('下载并安装');
  const progressText = task && (task.progress >= 0
    ? task.progress + '%'
    : task.message.split(' · ').at(-1)?.match(/^[\d.]+ MB$/)?.[0] || t('下载中'));
  return (
    <Button className={compact ? 'workshop-download' : undefined} title={task?.message || text}
      aria-label={(progressText || text) + ' · ' + title} aria-busy={!!task}
      disabled={disabled || nativeState?.busy || downloads.activeCount > 0}
      onClick={() => downloads.start({
        method: 'workshop.download', params: { appId, id, title, expectedMod, expectedVersion: version },
        name: title, source: t('{game} 创意工坊', { game: appId === 1281930 ? 'tModLoader' : 'Terraria' }),
      })}>
      {task ? <span className="steam-spinner workshop-progress" aria-hidden="true" /> : <Icon name="download" />}
      {task ? <span>{progressText}</span> : !compact && text}
    </Button>
  );
}
