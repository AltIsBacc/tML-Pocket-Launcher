using System;
using System.IO;
using System.Runtime.InteropServices;
using System.Text;
using Microsoft.Xna.Framework;
using Newtonsoft.Json;
using Newtonsoft.Json.Linq;
using Terraria.GameInput;
using Terraria;

namespace MobileJoystick;

public partial class MobileMenuSystem
{
    [DllImport("main", EntryPoint = "tml_pocket_bridge_open_control_properties")]
    private static extern int ShowControlProperties([MarshalAs(UnmanagedType.LPStr)] string token);
    [DllImport("main", EntryPoint = "tml_pocket_bridge_poll_editor_command")]
    private static extern int ReadPropertyResult([Out] byte[] buffer, int capacity);

    private string propertySession, propertyFile;
    private MobileCustomControl propertyOwner;
    private readonly byte[] propertyReply = new byte[64];

    private void OpenControlProperties(MobileCustomControl control, int width, int height)
    {
        if (propertySession != null) return;
        propertyOwner = control;
        propertySession = Guid.NewGuid().ToString("N");
        try {
            propertyFile = Path.Combine(Environment.GetEnvironmentVariable("TML_ANDROID_CACHE"), "control-" + propertySession + ".json");
            var config = MobileJoystickConfig.Instance;
            float reference = MobileJoystickLayout.GetControlScale(null, width, height);
            MobileInterfaceRegionLayout hotbar = null;
            float maximumScale = 2f;
            if (MobileJoystickLayout.IsHotbarButton(editorDraft, control)) {
                var center = MobileJoystickLayout.CreateHotbarLayout(MobileJoystickConfig.Instance, width, height).Center;
                var range = EditorSizeRange(control, width, height);
                hotbar = new() { CenterX = center.X / width, CenterY = center.Y / height, Scale = range.Value };
                maximumScale = range.Maximum;
            }
            var snapshot = new { control, hotbar, maximumScale, aspect = (float)width / height,
                controlScale = config.ControlScale, uiScale = MobileJoystickLayout.GetHudScale(width, height) / reference };
            File.WriteAllText(propertyFile, JsonConvert.SerializeObject(snapshot));
            if (ShowControlProperties(propertySession) == 0) throw new IOException("Control properties unavailable");
            ResetInput();
        } catch (Exception error) {
            MobileControlsSession.Logger.Warn("Could not open control properties", error);
            Main.NewText(T("SettingsCouldNotBeSavedCheckFilePermissionsAndRetry"), Color.OrangeRed);
            CloseControlProperties();
        }
    }

    private bool PollControlProperties()
    {
        if (propertySession == null) return false;
        pressed = released = down = false;
        int length = ReadPropertyResult(propertyReply, propertyReply.Length);
        if (length <= 0) return true;
        string reply = Encoding.ASCII.GetString(propertyReply, 0, length);
        if (reply != "+" + propertySession && reply != "-" + propertySession) return true;
        try {
            if (reply[0] == '+' && page == Page.TouchEditor && touchEditorView == TouchEditorView.Edit &&
                propertyOwner == SelectedCustomControl()) {
                var result = JObject.Parse(File.ReadAllText(propertyFile));
                var edited = (result["control"] ?? result).ToObject<MobileCustomControl>();
                if (edited?.Id == propertyOwner.Id && edited.Kind == propertyOwner.Kind) {
                    var checkedPreset = new MobileCustomPreset();
                    checkedPreset.Controls.Add(edited);
                    MobileCustomControls.Validate(checkedPreset);
                    if (checkedPreset.Controls.Count != 1) throw new InvalidDataException("Invalid control properties");
                    if (result["hotbar"] is JObject changed && MobileJoystickLayout.IsHotbarButton(editorDraft, propertyOwner)) {
                        var placement = changed.ToObject<MobileInterfaceRegionLayout>();
                        if (!float.IsFinite(placement.CenterX) || !float.IsFinite(placement.CenterY) || !float.IsFinite(placement.Scale))
                            throw new InvalidDataException("Invalid hotbar placement");
                        int width = PlayerInput.RealScreenWidth, height = PlayerInput.RealScreenHeight;
                        PlaceEditorHotbar(new Vector2(placement.CenterX * width, placement.CenterY * height), placement.Scale, width, height);
                    }
                    editorDraft.Controls[editorDraft.Controls.IndexOf(propertyOwner)] = edited;
                    RecordCustomEdit();
                }
            }
        } catch (Exception error) {
            MobileControlsSession.Logger.Warn("Could not apply control properties", error);
            Main.NewText(T("SettingsCouldNotBeSavedCheckFilePermissionsAndRetry"), Color.OrangeRed);
        } finally {
            CloseControlProperties();
            ResetInput();
        }
        return true;
    }

    private void CloseControlProperties()
    {
        if (propertyFile != null) {
            try { File.Delete(propertyFile); }
            catch (IOException error) { MobileControlsSession.Logger.Warn("Could not remove control draft", error); }
        }
        propertyFile = propertySession = null;
        propertyOwner = null;
    }
}
