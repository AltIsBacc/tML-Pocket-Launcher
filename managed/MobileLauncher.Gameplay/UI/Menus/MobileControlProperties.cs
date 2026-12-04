using System;
using System.IO;
using System.Runtime.InteropServices;
using System.Text;
using Microsoft.Xna.Framework;
using Newtonsoft.Json;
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
            float radius = CustomControlRadius(control);
            Vector2 dimensions = control.Launcher?.Dimensions(height, control.Size) ?? new Vector2(2 * radius);
            var snapshot = new { control, aspect = (float)width / height,
                baseWidth = dimensions.X / (height * control.Size), baseHeight = dimensions.Y / (height * control.Size) };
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
                var edited = JsonConvert.DeserializeObject<MobileCustomControl>(File.ReadAllText(propertyFile));
                if (edited?.Id == propertyOwner.Id && edited.Kind == propertyOwner.Kind) {
                    var checkedPreset = new MobileCustomPreset();
                    checkedPreset.Controls.Add(edited);
                    MobileCustomControls.Validate(checkedPreset);
                    if (checkedPreset.Controls.Count != 1) throw new InvalidDataException("Invalid control properties");
                    ConstrainCustomControl(edited, Terraria.GameInput.PlayerInput.RealScreenWidth, Terraria.GameInput.PlayerInput.RealScreenHeight);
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
