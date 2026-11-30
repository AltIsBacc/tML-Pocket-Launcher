using System;
using System.Collections.Generic;
using Microsoft.Xna.Framework;
using Microsoft.Xna.Framework.Graphics;
using ReLogic.Content;
using Terraria;

namespace MobileJoystick;

internal static class InventorySkinArt
{
	private static readonly Dictionary<(string, string), Asset<Texture2D>> textures = new();
	private static readonly Dictionary<string, bool> originalArt = new(StringComparer.Ordinal);
	private static MobileInterfaceLayoutProfile Profile => (Main.ingameOptionsWindow ? MobileMenuSystem.InterfaceLayoutDraft : null) ?? MobileJoystickConfig.Instance?.InterfaceLayout;

	internal static bool DrawElement(SpriteBatch batch, string id, Rectangle bounds, Color tint)
	{
		return id != null && bounds.Width > 0 && bounds.Height > 0
			&& Profile?.InventoryElementTextures?.TryGetValue(id, out var png) == true
			&& CustomControlTextures.Draw(batch, png, bounds.Center.ToVector2(), bounds.Size(), tint, stretch: true);
	}

	internal static bool Available => MobileInterfaceSkin.Active ||
		Profile?.InventoryElementTextures?.Count > 0 || Profile?.InventoryTextures?.Count > 0 || !UiTextureAssets.Available;

	internal static bool Draw(SpriteBatch batch, string key, Rectangle bounds, Color tint, float fit = 1f, bool preserveAspect = false)
	{
		if (bounds.Width < 1 || bounds.Height < 1 || string.IsNullOrEmpty(key)) return false;
		var profile = Profile;
		var size = new Vector2(bounds.Width, bounds.Height) * fit;
		bool stretch = fit == 1f && !preserveAspect;
		if (profile?.InventoryTextures?.TryGetValue(key, out var png) == true &&
			CustomControlTextures.Draw(batch, png, bounds.Center.ToVector2(), size, tint, stretch: stretch)) return true;
		string style = profile?.Style;
		if (style is not ("calamity" or "player")) {
			if (!originalArt.TryGetValue(key, out var exists))
				originalArt[key] = exists = UiTextureAssets.HasAsset("MobileInventory/" + key);
			if (exists) return false;
			style = "calamity";
		}
		if (!textures.TryGetValue((style, key), out var asset)) {
			using var stream = UiTextureAssets.Open($"InventorySkins/{style}/{key}.png");
			asset = stream == null ? null : Main.Assets.CreateUntracked<Texture2D>(stream, ".png", AssetRequestMode.ImmediateLoad);
			textures.Add((style, key), asset);
		}
		if (asset == null) return false;
		if (!stretch) size = asset.Value.Size() * Math.Min(size.X / asset.Value.Width, size.Y / asset.Value.Height);
		var dest = stretch ? bounds : new Rectangle((int)(bounds.Center.X - size.X / 2), (int)(bounds.Center.Y - size.Y / 2),
			Math.Max(1, (int)size.X), Math.Max(1, (int)size.Y));
		batch.Draw(asset.Value, dest, tint);
		return true;
	}

	internal static void Unload() {
		foreach (var texture in textures.Values) texture?.Dispose();
		textures.Clear();
		originalArt.Clear();
	}
}
