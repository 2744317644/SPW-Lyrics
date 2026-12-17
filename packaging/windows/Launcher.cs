using System;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.IO.Compression;
using System.Reflection;
using System.Text;
using System.Threading;
using System.Windows.Forms;

[assembly: AssemblyTitle("SPW Lyrics")]
[assembly: AssemblyProduct("SPW Lyrics")]
[assembly: AssemblyDescription("SPW Lyrics 音乐标签编辑器")]
[assembly: AssemblyVersion("1.0.0.0")]
[assembly: AssemblyFileVersion("1.0.0.0")]

namespace SpwLyricsLauncher
{
    internal static class Program
    {
        // 该值由 build-portable.ps1 在打包时写入，用来判断已解压的组件是否与当前 exe 匹配。
        private const string BuildId = "__BUILD_ID__";
        private const string ResourceName = "SPWLyrics.payload.zip";
        private const string MutexName = "Local\\SPWLyricsLauncherExtract";
        private const string MarkerName = ".launcher-build";

        [STAThread]
        private static int Main(string[] args)
        {
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);

            try
            {
                string appRoot = Path.Combine(
                    Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                    "Programs", "SPW Lyrics");
                string exePath = Path.Combine(appRoot, "SPW Lyrics.exe");

                if (!IsUpToDate(appRoot, exePath))
                {
                    bool ready = false;
                    using (Mutex mutex = new Mutex(false, MutexName))
                    {
                        bool owned = false;
                        try
                        {
                            try { owned = mutex.WaitOne(TimeSpan.FromMinutes(3)); }
                            catch (AbandonedMutexException) { owned = true; }
                            if (!owned)
                            {
                                MessageBox.Show(
                                    "另一个 SPW Lyrics 实例正在准备运行组件，请稍后重试。",
                                    "SPW Lyrics", MessageBoxButtons.OK, MessageBoxIcon.Warning);
                                return 1;
                            }

                            if (!IsUpToDate(appRoot, exePath))
                            {
                                Extract(appRoot);
                            }
                            File.WriteAllText(Path.Combine(appRoot, MarkerName), BuildId, Encoding.UTF8);
                            ready = true;
                        }
                        finally
                        {
                            if (owned) mutex.ReleaseMutex();
                        }
                    }
                    if (!ready) return 1;
                }

                return Launch(exePath, appRoot, args);
            }
            catch (Exception ex)
            {
                MessageBox.Show(
                    "启动 SPW Lyrics 失败：\n\n" + ex.Message,
                    "SPW Lyrics", MessageBoxButtons.OK, MessageBoxIcon.Error);
                return 1;
            }
        }

        private static bool IsUpToDate(string appRoot, string exePath)
        {
            try
            {
                string marker = Path.Combine(appRoot, MarkerName);
                return File.Exists(exePath)
                    && File.Exists(marker)
                    && File.ReadAllText(marker, Encoding.UTF8).Trim() == BuildId;
            }
            catch
            {
                return false;
            }
        }

        private static int Launch(string exePath, string appRoot, string[] args)
        {
            ProcessStartInfo startInfo = new ProcessStartInfo();
            startInfo.FileName = exePath;
            startInfo.WorkingDirectory = appRoot;
            startInfo.UseShellExecute = false;
            startInfo.Arguments = JoinArguments(args);
            Process.Start(startInfo);
            return 0;
        }

        private static string JoinArguments(string[] args)
        {
            if (args == null || args.Length == 0) return "";
            StringBuilder builder = new StringBuilder();
            foreach (string arg in args)
            {
                if (builder.Length > 0) builder.Append(' ');
                builder.Append(QuoteArgument(arg));
            }
            return builder.ToString();
        }

        private static string QuoteArgument(string arg)
        {
            if (arg == null) return "\"\"";
            if (arg.Length > 0 && arg.IndexOfAny(new char[] { ' ', '\t', '\n', '\v', '"' }) < 0)
                return arg;

            StringBuilder builder = new StringBuilder();
            builder.Append('"');
            int backslashes = 0;
            foreach (char ch in arg)
            {
                if (ch == '\\')
                {
                    backslashes++;
                }
                else if (ch == '"')
                {
                    builder.Append('\\', backslashes * 2 + 1);
                    builder.Append('"');
                    backslashes = 0;
                }
                else
                {
                    if (backslashes > 0)
                    {
                        builder.Append('\\', backslashes);
                        backslashes = 0;
                    }
                    builder.Append(ch);
                }
            }
            if (backslashes > 0) builder.Append('\\', backslashes * 2);
            builder.Append('"');
            return builder.ToString();
        }

        private static void Extract(string appRoot)
        {
            string marker = Path.Combine(appRoot, MarkerName);
            try
            {
                if (File.Exists(marker)) File.Delete(marker);
            }
            catch
            {
                // 如果旧标记无法删除，下面的 IsUpToDate 仍会判定需要重新解压。
            }

            Directory.CreateDirectory(appRoot);
            string rootWithSeparator = appRoot.TrimEnd(Path.DirectorySeparatorChar)
                + Path.DirectorySeparatorChar;

            using (Stream resource = Assembly.GetExecutingAssembly().GetManifestResourceStream(ResourceName))
            {
                if (resource == null)
                {
                    throw new InvalidOperationException("程序缺少内嵌的运行组件，文件可能已损坏。");
                }

                using (ZipArchive archive = new ZipArchive(resource, ZipArchiveMode.Read))
                {
                    int total = archive.Entries.Count;
                    using (ExtractForm form = new ExtractForm(total))
                    {
                        form.Show();
                        Application.DoEvents();
                        int done = 0;
                        foreach (ZipArchiveEntry entry in archive.Entries)
                        {
                            string relative = entry.FullName.Replace('/', Path.DirectorySeparatorChar);
                            string destination = Path.GetFullPath(Path.Combine(appRoot, relative));
                            if (!destination.StartsWith(rootWithSeparator, StringComparison.OrdinalIgnoreCase)
                                && !string.Equals(destination, appRoot, StringComparison.OrdinalIgnoreCase))
                            {
                                throw new InvalidDataException("运行组件包含非法路径。");
                            }

                            if (relative.EndsWith(Path.DirectorySeparatorChar.ToString(), StringComparison.Ordinal))
                            {
                                Directory.CreateDirectory(destination);
                            }
                            else
                            {
                                Directory.CreateDirectory(Path.GetDirectoryName(destination));
                                using (Stream input = entry.Open())
                                using (FileStream output = new FileStream(
                                    destination, FileMode.Create, FileAccess.Write, FileShare.None))
                                {
                                    byte[] buffer = new byte[81920];
                                    int read;
                                    while ((read = input.Read(buffer, 0, buffer.Length)) > 0)
                                    {
                                        output.Write(buffer, 0, read);
                                    }
                                }
                                done++;
                                if ((done % 16) == 0)
                                {
                                    form.SetProgress(done, total);
                                    Application.DoEvents();
                                }
                            }
                        }
                        form.SetProgress(done, total);
                        Application.DoEvents();
                    }
                }
            }
        }

        private sealed class ExtractForm : Form
        {
            private readonly ProgressBar progressBar;
            private readonly Label label;

            public ExtractForm(int total)
            {
                Text = "SPW Lyrics";
                ClientSize = new Size(420, 112);
                FormBorderStyle = FormBorderStyle.FixedDialog;
                StartPosition = FormStartPosition.CenterScreen;
                MaximizeBox = false;
                MinimizeBox = false;
                ControlBox = false;
                ShowInTaskbar = true;
                Icon = System.Drawing.Icon.ExtractAssociatedIcon(Application.ExecutablePath);

                label = new Label();
                label.Text = "首次启动：正在准备运行组件…";
                label.AutoSize = false;
                label.Location = new Point(22, 20);
                label.Size = new Size(376, 24);
                Controls.Add(label);

                progressBar = new ProgressBar();
                progressBar.Location = new Point(22, 56);
                progressBar.Size = new Size(376, 18);
                progressBar.Minimum = 0;
                progressBar.Maximum = Math.Max(1, total);
                progressBar.Style = ProgressBarStyle.Continuous;
                Controls.Add(progressBar);
            }

            public void SetProgress(int done, int total)
            {
                progressBar.Maximum = Math.Max(1, total);
                progressBar.Value = Math.Min(progressBar.Maximum, Math.Max(0, done));
            }
        }
    }
}
