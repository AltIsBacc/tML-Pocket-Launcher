import { useState, type ReactNode } from 'react';
import { WorkspaceTabs } from '../components/ui';
import { useTranslation } from '../i18n';
import { Announcements } from './announcements';

export function HomeDashboard({
  children,
  overview,
}: {
  children: ReactNode;
  overview: ReactNode;
}) {
  const { t } = useTranslation();
  const [section, setSection] = useState('dashboard');
  return (
    <WorkspaceTabs
      label={t('首页')}
      value={section}
      onChange={setSection}
      items={[
        { value: 'dashboard', label: t('工作台'), content: children },
        { value: 'overview', label: t('配置概览'), content: overview },
        { value: 'news', label: t('更新公告'), content: <Announcements /> },
      ]}
    />
  );
}

export function GameCover({ ready }: { ready: number }) {
  const { t } = useTranslation();
  return (
    <header className="game-cover">
      <div>
        <span>{t('游戏准备')}</span>
        <h2>tModLoader</h2>
      </div>
      <span className="cover-status">{t('{ready} / {total} 已就绪', { ready, total: 3 })}</span>
    </header>
  );
}
