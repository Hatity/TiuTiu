using System;
using System.Diagnostics;
using System.IO;
using System.Windows.Forms;

[assembly: System.Reflection.AssemblyTitle("TiuTiu")]
[assembly: System.Reflection.AssemblyDescription("TiuTiu 电脑版")]
[assembly: System.Reflection.AssemblyProduct("TiuTiu")]
[assembly: System.Reflection.AssemblyCompany("Natity")]
[assembly: System.Reflection.AssemblyVersion("1.0.0.0")]

static class Program
{
    const string Url = "https://tt.natity.org/pc/";

    [STAThread]
    static void Main(string[] args)
    {
        try
        {
            string profile = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                "TiuTiuPC");
            Directory.CreateDirectory(profile);

            string browser = FindBrowser();
            if (browser != null)
            {
                string a = "--app=" + Url +
                           " --user-data-dir=\"" + profile + "\"" +
                           " --window-size=1220,840" +
                           " --no-first-run --no-default-browser-check";
                if (args != null && args.Length > 0 && args[0] == "--debug")
                    a += " --auto-open-devtools-for-tabs";

                ProcessStartInfo psi = new ProcessStartInfo(browser, a);
                psi.UseShellExecute = false;
                Process.Start(psi);
                return;
            }

            // 没找到 Edge/Chrome 就用系统默认浏览器
            Process.Start(new ProcessStartInfo(Url) { UseShellExecute = true });
        }
        catch (Exception ex)
        {
            MessageBox.Show("启动失败：" + ex.Message + "\n\n请直接用浏览器打开 " + Url,
                "TiuTiu", MessageBoxButtons.OK, MessageBoxIcon.Warning);
        }
    }

    static string FindBrowser()
    {
        string[] candidates = new string[]
        {
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86),
                @"Microsoft\Edge\Application\msedge.exe"),
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles),
                @"Microsoft\Edge\Application\msedge.exe"),
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles),
                @"Google\Chrome\Application\chrome.exe"),
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86),
                @"Google\Chrome\Application\chrome.exe"),
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                @"Google\Chrome\Application\chrome.exe")
        };
        foreach (string p in candidates)
            if (!string.IsNullOrEmpty(p) && File.Exists(p)) return p;
        return null;
    }
}
