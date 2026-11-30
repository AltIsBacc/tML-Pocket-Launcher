import { useState } from 'react';
import { Button } from '../../components/ui';
import { LabeledSelect } from '../../components/form-controls';
import { useTranslation } from '../../i18n';
import type { ControlArtworkMap } from './control-artwork';
import { ControlTexturePicker } from './controls-properties';
import type { InterfaceStyle } from './interface-preview';
import catalog from '../../../public/inventory-skins/catalog.json';

const categories = [
  '时装',
  '家具',
  '装备',
  '消耗品',
  '材料',
  '工具',
  '方块',
  '其他',
  '配饰',
  '全部',
  '武器',
  '护甲',
];
const labels: Record<string, string> = {
  Slot: '空物品格',
  SlotOccupied: '已占用物品格',
  SlotSelected: '选中物品格',
  SlotNew: '新物品格',
  SlotFavorite: '收藏物品格',
  SlotFavoriteSelected: '选中的收藏格',
  SlotGreen: '绿色装备格',
  SlotTeal: '蓝绿色装备格',
  SlotShop: '商店格',
  SlotPink: '粉色装备格',
  SlotPurple: '紫色物品格',
  EmptyCoin: '钱币空槽',
  EmptyAmmo: '弹药空槽',
  EmptyHead: '头盔空槽',
  EmptyBody: '胸甲空槽',
  EmptyLegs: '护腿空槽',
  EmptyAccessory: '配饰空槽',
  EmptyDye: '染料空槽',
  EmptyGrapple: '钩爪空槽',
  EmptyMount: '坐骑空槽',
  EmptyPet: '宠物空槽',
  EmptyLightPet: '光源宠物空槽',
  EmptyMinecart: '矿车空槽',
  EmptyVanityHead: '时装头部空槽',
  EmptyVanityBody: '时装上身空槽',
  EmptyVanityLegs: '时装腿部空槽',
  EmptyVanityAccessory: '时装配饰空槽',
  Bag: '背包',
  Craft: '制作',
  Search: '搜索',
  Sort: '整理',
  QuickStack: '快速堆叠',
  Restock: '补充堆叠',
  Trash: '垃圾桶',
  Favorite: '收藏',
  Unfavorite: '取消收藏',
  Settings: '设置',
  Equipment: '装备',
  BlockSwapOff: '关闭方块替换',
  BlockSwapOn: '开启方块替换',
  CraftEmpty: '空配方',
  Defense: '防御',
  Deposit: '存入',
  Grid: '装备分页',
  House: '住房',
  InventorySort: '整理工具',
  Loadout: '装备配置',
  Loot: '取出',
  Pvp: '队伍与 PvP',
  QuickStackCurrent: '堆叠到当前容器',
  QuickStackNearby: '堆叠到附近容器',
  Ruler: '标尺',
  SliderKnob: '滑块',
  SliderTrack: '滑轨',
  Split: '拆分堆叠',
  TabSelected: '当前标签',
  Tool: '工具框',
  ToolOutline: '工具轮廓',
  ToolSelected: '选中工具框',
  VisibilityOff: '隐藏装备',
  VisibilityOn: '显示装备',
};
function category(key: string) {
  if (key.startsWith('Slot') || key.startsWith('Tab') || key.startsWith('Tool'))
    return '格子与边框';
  if (key.startsWith('Empty')) return '空槽提示';
  if (/^Category\d+$/.test(key)) return '制作分类';
  return '操作与图标';
}
function textureName(key: string, t: (key: string) => string) {
  const categoryIndex = /^Category(\d+)$/.exec(key);
  return categoryIndex
    ? t(categories[Number(categoryIndex[1])] ?? key)
    : t(labels[key] ?? key.replace(/([a-z])([A-Z])/g, '$1 $2'));
}
export function inventoryArtwork(
  native: ControlArtworkMap,
  style?: InterfaceStyle,
  overrides?: Record<string, string>,
) {
  const textures = { ...native };
  for (const key of catalog) {
    const id = 'MobileInventory/' + key;
    const replacement = overrides?.[key];
    if (replacement?.startsWith('data:image/png;base64,')) textures[id] = replacement;
    else if (style || !textures[id])
      textures[id] =
        '/inventory-skins/' + (style === 'player' ? 'player' : 'calamity') + '/' + key + '.png';
  }
  return textures;
}
export function InventoryTextureEditor({
  textures,
  overrides,
  onChange,
}: {
  textures: ControlArtworkMap;
  overrides?: Record<string, string>;
  onChange: (key: string, uri?: string) => void;
}) {
  const { t } = useTranslation();
  const [group, setGroup] = useState('格子与边框');
  const [selected, setSelected] = useState('Slot');
  const keys = catalog.filter((key) => category(key) === group);
  const key = keys.includes(selected) ? selected : keys[0];
  const source = textures['MobileInventory/' + key];
  return (
    <details className="controls-details inventory-texture-editor">
      <summary>{t('背包贴图')}</summary>
      <LabeledSelect
        className="controls-field"
        label={t('贴图类别')}
        value={group}
        onChange={setGroup}
        options={['格子与边框', '空槽提示', '制作分类', '操作与图标'].map((value) => [
          value,
          t(value),
        ])}
      />
      <LabeledSelect
        className="controls-field"
        label={t('贴图元素')}
        value={key}
        onChange={setSelected}
        options={keys.map((value) => [value, textureName(value, t)])}
      />
      <div className="inventory-texture-sample">
        {source && <img alt={textureName(key, t)} src={source} />}
        <code>{key}</code>
      </div>
      <ControlTexturePicker key={key} label="替换贴图" onChange={(uri) => onChange(key, uri)} />
      <Button disabled={!overrides?.[key]} onClick={() => onChange(key)}>
        {t('恢复此贴图')}
      </Button>
    </details>
  );
}
