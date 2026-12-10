using System;
using System.Collections;
using System.Collections.Generic;
using System.Drawing;
using System.IO;
using System.Net;
using System.Text;
using System.Threading;
using System.Web.Script.Serialization;
using System.Windows.Forms;

[assembly: System.Reflection.AssemblyTitle("TiuTiu")]
[assembly: System.Reflection.AssemblyDescription("TiuTiu 电脑版")]
[assembly: System.Reflection.AssemblyProduct("TiuTiu")]
[assembly: System.Reflection.AssemblyCompany("Natity")]
[assembly: System.Reflection.AssemblyVersion("2.0.0.0")]

static class C
{
    public static readonly Color Bg = Color.FromArgb(14, 16, 19);
    public static readonly Color Side = Color.FromArgb(18, 21, 26);
    public static readonly Color Card = Color.FromArgb(23, 26, 31);
    public static readonly Color Card2 = Color.FromArgb(31, 35, 42);
    public static readonly Color Line = Color.FromArgb(35, 39, 46);
    public static readonly Color Text = Color.FromArgb(232, 234, 237);
    public static readonly Color Sub = Color.FromArgb(138, 144, 153);
    public static readonly Color Accent = Color.FromArgb(10, 132, 255);
    public static readonly Color Mine = Color.FromArgb(10, 132, 255);
    public static readonly Color Other = Color.FromArgb(35, 40, 48);
}

static class Api
{
    public const string Base = "https://tt.natity.org";
    public static string Token = "";
    public static Dictionary<string, object> Me;
    static readonly JavaScriptSerializer Js = new JavaScriptSerializer();

    public static Dictionary<string, object> Call(string path, string method, object body)
    {
        HttpWebRequest req = (HttpWebRequest)WebRequest.Create(Base + path);
        req.Method = method;
        req.Timeout = 25000;
        req.UserAgent = "TiuTiu-PC";
        req.ContentType = "application/json";
        if (!string.IsNullOrEmpty(Token)) req.Headers["Authorization"] = "Bearer " + Token;

        if (body != null)
        {
            string json = Js.Serialize(body);
            byte[] data = Encoding.UTF8.GetBytes(json);
            req.ContentLength = data.Length;
            using (Stream s = req.GetRequestStream()) s.Write(data, 0, data.Length);
        }

        string text;
        try
        {
            using (HttpWebResponse res = (HttpWebResponse)req.GetResponse())
            using (StreamReader r = new StreamReader(res.GetResponseStream(), Encoding.UTF8))
                text = r.ReadToEnd();
        }
        catch (WebException ex)
        {
            if (ex.Response != null)
                using (StreamReader r = new StreamReader(ex.Response.GetResponseStream(), Encoding.UTF8))
                    text = r.ReadToEnd();
            else
                throw new Exception("连不上服务器，请检查网络（" + ex.Message + "）");
        }

        Dictionary<string, object> o = Js.Deserialize<Dictionary<string, object>>(text);
        if (o == null) throw new Exception("返回内容异常");
        object ok;
        if (!o.TryGetValue("ok", out ok) || !(ok is bool && (bool)ok))
        {
            object msg;
            throw new Exception(o.TryGetValue("message", out msg) && msg != null
                ? msg.ToString() : "请求失败");
        }
        object d;
        return o.TryGetValue("data", out d) ? d as Dictionary<string, object> : null;
    }

    public static List<object> CallList(string path)
    {
        HttpWebRequest req = (HttpWebRequest)WebRequest.Create(Base + path);
        req.Method = "GET";
        req.Timeout = 25000;
        req.UserAgent = "TiuTiu-PC";
        if (!string.IsNullOrEmpty(Token)) req.Headers["Authorization"] = "Bearer " + Token;
        string text;
        using (HttpWebResponse res = (HttpWebResponse)req.GetResponse())
        using (StreamReader r = new StreamReader(res.GetResponseStream(), Encoding.UTF8))
            text = r.ReadToEnd();
        Dictionary<string, object> o = Js.Deserialize<Dictionary<string, object>>(text);
        List<object> outList = new List<object>();
        object d;
        if (o == null || !o.TryGetValue("data", out d) || d == null) return outList;

        if (d is List<object>) return (List<object>)d;
        if (d is object[])
        {
            foreach (object x in (object[])d) outList.Add(x);
            return outList;
        }
        if (d is ArrayList)
        {
            foreach (object x in (ArrayList)d) outList.Add(x);
            return outList;
        }
        return outList;
    }

    public static List<object> ToList(object o)
    {
        List<object> r = new List<object>();
        if (o == null) return r;
        if (o is List<object>) return (List<object>)o;
        if (o is object[]) { foreach (object x in (object[])o) r.Add(x); return r; }
        if (o is ArrayList) { foreach (object x in (ArrayList)o) r.Add(x); return r; }
        return r;
    }

    public static string S(Dictionary<string, object> o, string k)
    {
        object v;
        return o != null && o.TryGetValue(k, out v) && v != null ? v.ToString() : "";
    }
    public static int I(Dictionary<string, object> o, string k)
    {
        object v;
        int n;
        return o != null && o.TryGetValue(k, out v) && v != null && int.TryParse(v.ToString(), out n) ? n : 0;
    }
    public static long L(Dictionary<string, object> o, string k)
    {
        object v;
        long n;
        return o != null && o.TryGetValue(k, out v) && v != null && long.TryParse(v.ToString(), out n) ? n : 0;
    }
}

static class Program
{
    public static string LogPath
    {
        get
        {
            string d = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "TiuTiu");
            Directory.CreateDirectory(d);
            return Path.Combine(d, "startup.log");
        }
    }

    public static Icon AppIcon()
    {
        try
        {
            var asm = System.Reflection.Assembly.GetExecutingAssembly();
            using (Stream st = asm.GetManifestResourceStream("TiuTiu.tiutiu.ico"))
                if (st != null) return new Icon(st);
        }
        catch { }
        return null;
    }

    public static void Log(string t)
    {
        try { File.AppendAllText(LogPath, DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss") + "  " + t + "\r\n"); }
        catch { }
    }

    [STAThread]
    static void Main()
    {
        try
        {
            Log("==== 启动 ====");
            try
            {
                ServicePointManager.SecurityProtocol =
                    (SecurityProtocolType)3072 | (SecurityProtocolType)768 | SecurityProtocolType.Tls;
                ServicePointManager.Expect100Continue = false;
                ServicePointManager.DefaultConnectionLimit = 12;
                Log("TLS: " + ServicePointManager.SecurityProtocol);
            }
            catch (Exception tex) { Log("TLS 设置失败: " + tex.Message); }
            Log("OS: " + Environment.OSVersion + " / CLR: " + Environment.Version);
            Log("exe: " + Application.ExecutablePath);
            string[] argv = Environment.GetCommandLineArgs();
            for (int i = 0; i + 2 < argv.Length; i++)
            {
                if (argv[i] == "--login")
                {
                    try
                    {
                        var body = new Dictionary<string, object> {
                            { "username", argv[i + 1] }, { "password", argv[i + 2] } };
                        var d = Api.Call("/api/auth/login", "POST", body);
                        Api.Token = Api.S(d, "token");
                        object uo;
                        var user = new Dictionary<string, object>();
                        if (d != null && d.TryGetValue("user", out uo)) user = uo as Dictionary<string, object>;
                        Api.Me = user;
                        Log("自动登录成功 #" + Api.S(user, "no"));
                        Application.Run(new MainForm());
                        return;
                    }
                    catch (Exception ex) { Log("自动登录失败: " + ex.Message); }
                }
            }

            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            Log("准备显示登录窗口");
            Application.Run(new LoginForm());
            Log("正常退出");
        }
        catch (Exception ex)
        {
            Log("崩溃: " + ex);
            try
            {
                MessageBox.Show(
                    "TiuTiu 启动失败：\n\n" + ex.GetType().Name + "\n" + ex.Message +
                    "\n\n详细信息已写入：\n" + LogPath,
                    "TiuTiu", MessageBoxButtons.OK, MessageBoxIcon.Error);
            }
            catch { }
        }
    }
}

class LoginForm : Form
{
    RoundPanel card = new RoundPanel();
    TextBox no = new TextBox();
    TextBox pwd = new TextBox();
    Label msg = new Label();
    Label hintNo = new Label();
    Label hintPwd = new Label();

    const int W = 620, H = 500;

    public LoginForm()
    {
        Text = "TiuTiu";
        try { Icon = Program.AppIcon(); } catch { }
        ClientSize = new Size(W, H);
        FormBorderStyle = FormBorderStyle.FixedSingle;
        MaximizeBox = false;
        StartPosition = FormStartPosition.CenterScreen;
        BackColor = C.Bg;
        ForeColor = C.Text;
        Font = new Font("Microsoft YaHei UI", 10f);

        Panel logo = new Panel();
        logo.Size = new Size(104, 104);
        logo.Location = new Point(40, 52);
        logo.BackColor = C.Bg;
        logo.Paint += (a, e) =>
        {
            e.Graphics.SmoothingMode = System.Drawing.Drawing2D.SmoothingMode.AntiAlias;
            using (var path = RoundPanel.Rounded(new Rectangle(0, 0, 103, 103), 24))
            using (var b = new SolidBrush(Color.FromArgb(6, 7, 9)))
                e.Graphics.FillPath(b, path);
            using (Font f = new Font("Segoe UI", 56, FontStyle.Bold))
            using (Brush b = new SolidBrush(Color.White))
            {
                SizeF sz = e.Graphics.MeasureString("T", f);
                e.Graphics.DrawString("T", f, b, (104 - sz.Width) / 2, (104 - sz.Height) / 2 + 6);
            }
        };
        Controls.Add(logo);

        Label title = new Label();
        title.Text = "TiuTiu";
        title.Font = new Font("Microsoft YaHei UI", 30, FontStyle.Bold);
        title.ForeColor = C.Text;
        title.AutoSize = true;
        title.Location = new Point(168, 58);
        Controls.Add(title);

        Label sub = new Label();
        sub.Text = "轻一点，聊得近一点";
        sub.ForeColor = C.Sub;
        sub.AutoSize = true;
        sub.Font = new Font("Microsoft YaHei UI", 11f);
        sub.Location = new Point(172, 116);
        Controls.Add(sub);

        card.Size = new Size(540, 138);
        card.Location = new Point(40, 186);
        card.Radius = 18;
        card.Fill = C.Card;
        Controls.Add(card);

        MakeInput(card, no, hintNo, "TiuTiu号", 16);
        MakeInput(card, pwd, hintPwd, "密码", 72);
        pwd.UseSystemPasswordChar = true;

        Panel line = new Panel();
        line.BackColor = C.Line;
        line.Location = new Point(20, 68);
        line.Size = new Size(500, 1);
        card.Controls.Add(line);

        RoundButton go = new RoundButton();
        go.Text = "登 录";
        go.Size = new Size(540, 54);
        go.Location = new Point(40, 344);
        go.Radius = 16;
        go.Fill = C.Accent;
        go.ForeColor = Color.White;
        go.Font = new Font("Microsoft YaHei UI", 12.5f, FontStyle.Bold);
        go.Click += (a, e) => DoLogin();
        Controls.Add(go);

        msg.AutoSize = false;
        msg.TextAlign = ContentAlignment.MiddleCenter;
        msg.ForeColor = Color.FromArgb(240, 68, 56);
        msg.Font = new Font("Microsoft YaHei UI", 9f);
        msg.Location = new Point(40, 404);
        msg.Size = new Size(540, 22);
        Controls.Add(msg);

        Label regLink = new Label();
        regLink.Text = "注册账号";
        regLink.ForeColor = C.Accent;
        regLink.AutoSize = true;
        regLink.Cursor = Cursors.Hand;
        regLink.Font = new Font("Microsoft YaHei UI", 9.5f);
        regLink.Location = new Point(40, 436);
        regLink.Click += (a, e) => { using (var f = new RegisterForm()) f.ShowDialog(this); };
        Controls.Add(regLink);

        Label helpLink = new Label();
        helpLink.Text = "忘记密码";
        helpLink.ForeColor = C.Accent;
        helpLink.AutoSize = true;
        helpLink.Cursor = Cursors.Hand;
        helpLink.Font = new Font("Microsoft YaHei UI", 9.5f);
        helpLink.Location = new Point(508, 436);
        helpLink.Click += (a, e) => System.Diagnostics.Process.Start(
            new System.Diagnostics.ProcessStartInfo(Api.Base + "/") { UseShellExecute = true });
        Controls.Add(helpLink);

        Label agree = new Label();
        agree.Text = "登录即表示同意用户协议 · 账号由管理员或邮箱注册开通";
        agree.ForeColor = Color.FromArgb(104, 112, 124);
        agree.AutoSize = false;
        agree.TextAlign = ContentAlignment.MiddleCenter;
        agree.Font = new Font("Microsoft YaHei UI", 8.5f);
        agree.Size = new Size(540, 20);
        agree.Location = new Point(40, 462);
        Controls.Add(agree);

        AcceptButton = go;
        no.Focus();
    }

    void MakeInput(RoundPanel parent, TextBox box, Label hint, string text, int top)
    {
        box.Location = new Point(22, top + 4);
        box.Size = new Size(496, 28);
        box.BorderStyle = BorderStyle.None;
        box.BackColor = C.Card;
        box.ForeColor = C.Text;
        box.Font = new Font("Microsoft YaHei UI", 12.5f);
        parent.Controls.Add(box);

        hint.Text = text;
        hint.ForeColor = Color.FromArgb(110, 118, 130);
        hint.AutoSize = true;
        hint.BackColor = C.Card;
        hint.Font = new Font("Microsoft YaHei UI", 12f);
        hint.Location = new Point(24, top + 5);
        hint.Cursor = Cursors.IBeam;
        hint.Click += (a, e) => box.Focus();
        box.TextChanged += (a, e) => hint.Visible = box.Text.Length == 0;
        box.GotFocus += (a, e) => hint.Visible = box.Text.Length == 0;
        box.LostFocus += (a, e) => hint.Visible = box.Text.Length == 0;
        parent.Controls.Add(hint);
        hint.BringToFront();
    }

    void DoLogin()
    {
        string u = no.Text.Trim();
        string p = pwd.Text;
        if (u.Length == 0 || p.Length == 0) { msg.Text = "请填 TiuTiu号 和密码"; return; }
        msg.ForeColor = C.Sub;
        msg.Text = "登录中…";
        Cursor = Cursors.WaitCursor;
        ThreadPool.QueueUserWorkItem(_ =>
        {
            try
            {
                var body = new Dictionary<string, object> {
                    { "username", u }, { "password", p }
                };
                var d = Api.Call("/api/auth/login", "POST", body);
                Api.Token = Api.S(d, "token");
                var user = new Dictionary<string, object>();
                object uo;
                if (d != null && d.TryGetValue("user", out uo)) user = uo as Dictionary<string, object>;
                Api.Me = user;
                Program.Log("登录成功 #" + Api.S(user, "no"));
                Invoke((Action)(() =>
                {
                    Cursor = Cursors.Default;
                    new MainForm().Show();
                    Hide();
                }));
            }
            catch (Exception ex)
            {
                Program.Log("登录失败: " + ex.Message);
                Invoke((Action)(() =>
                {
                    Cursor = Cursors.Default;
                    msg.ForeColor = Color.FromArgb(240, 68, 56);
                    msg.Text = ex.Message;
                }));
            }
        });
    }

    protected override void OnFormClosed(FormClosedEventArgs e)
    {
        if (Application.OpenForms.Count == 0) Application.Exit();
        base.OnFormClosed(e);
    }
}

class ChatItem
{
    public int Id;
    public string Title = "";
    public string Type = "private";
    public int Members;
    public string Preview = "";
    public string Time = "";
    public override string ToString() { return Title; }
}



class RegisterForm : Form
{
    TextBox mail = new TextBox();
    TextBox code = new TextBox();
    TextBox name = new TextBox();
    TextBox pwd = new TextBox();
    Label msg = new Label();
    Button sendBtn = new Button();
    int cooldown = 0;
    System.Windows.Forms.Timer cd = new System.Windows.Forms.Timer();

    public RegisterForm()
    {
        Text = "注册 TiuTiu";
        try { Icon = Program.AppIcon(); } catch { }
        ClientSize = new Size(400, 430);
        FormBorderStyle = FormBorderStyle.FixedDialog;
        MaximizeBox = false;
        MinimizeBox = false;
        StartPosition = FormStartPosition.CenterParent;
        BackColor = C.Bg;
        ForeColor = Color.FromArgb(232, 234, 237);
        Font = new Font("Microsoft YaHei UI", 9.5f);

        Label t = new Label();
        t.Text = "注册账号";
        t.Font = new Font("Microsoft YaHei UI", 15, FontStyle.Bold);
        t.AutoSize = true;
        t.Location = new Point(28, 22);
        Controls.Add(t);

        Label s = new Label();
        s.Text = "需要邮箱验证码，注册后会告诉你 TiuTiu号";
        s.ForeColor = Color.FromArgb(138, 144, 153);
        s.AutoSize = true;
        s.Location = new Point(28, 56);
        Controls.Add(s);

        MakeField(mail, "邮箱地址", 92);
        MakeField(code, "6 位验证码", 140, 210);

        sendBtn.Text = "获取验证码";
        sendBtn.Location = new Point(250, 138);
        sendBtn.Size = new Size(122, 30);
        sendBtn.FlatStyle = FlatStyle.Flat;
        sendBtn.FlatAppearance.BorderSize = 0;
        sendBtn.BackColor = Color.FromArgb(31, 35, 42);
        sendBtn.ForeColor = Color.FromArgb(10, 132, 255);
        sendBtn.Click += (a, b) => SendCode();
        Controls.Add(sendBtn);

        MakeField(name, "名字（2-32 字，可重复）", 188);
        MakeField(pwd, "密码（至少 6 位）", 236);
        pwd.UseSystemPasswordChar = true;

        Button go = new Button();
        go.Text = "注 册";
        go.Location = new Point(28, 292);
        go.Size = new Size(344, 38);
        go.FlatStyle = FlatStyle.Flat;
        go.FlatAppearance.BorderSize = 0;
        go.BackColor = C.Accent;
        go.ForeColor = Color.White;
        go.Font = new Font("Microsoft YaHei UI", 10f, FontStyle.Bold);
        go.Click += (a, b) => DoRegister();
        Controls.Add(go);

        msg.Location = new Point(28, 342);
        msg.Size = new Size(344, 60);
        msg.TextAlign = ContentAlignment.TopCenter;
        msg.ForeColor = Color.FromArgb(240, 68, 56);
        Controls.Add(msg);

        cd.Interval = 1000;
        cd.Tick += (a, b) =>
        {
            cooldown--;
            if (cooldown <= 0) { cd.Stop(); sendBtn.Enabled = true; sendBtn.Text = "重新获取"; return; }
            sendBtn.Text = cooldown + "s";
        };
    }

    void MakeField(TextBox box, string hint, int y, int width = 344)
    {
        box.Location = new Point(28, y);
        box.Size = new Size(width, 30);
        box.BorderStyle = BorderStyle.FixedSingle;
        box.BackColor = Color.FromArgb(23, 26, 31);
        box.ForeColor = Color.White;
        box.Font = new Font("Microsoft YaHei UI", 10f);
        Controls.Add(box);

        Label l = new Label();
        l.Text = hint;
        l.ForeColor = C.Sub;
        l.AutoSize = true;
        l.Location = new Point(34, y + 6);
        l.BackColor = box.BackColor;
        l.Cursor = Cursors.IBeam;
        l.Click += (s, e) => box.Focus();
        box.TextChanged += (s, e) => l.Visible = box.Text.Length == 0;
        box.GotFocus += (s, e) => l.Visible = box.Text.Length == 0;
        box.LostFocus += (s, e) => l.Visible = box.Text.Length == 0;
        Controls.Add(l);
        l.BringToFront();
    }

    void SendCode()
    {
        string m = mail.Text.Trim();
        if (m.Length == 0) { msg.Text = "请先填邮箱"; return; }
        sendBtn.Enabled = false;
        sendBtn.Text = "发送中…";
        ThreadPool.QueueUserWorkItem(_ =>
        {
            try
            {
                var body = new Dictionary<string, object> { { "email", m } };
                Api.Call("/api/auth/email/request", "POST", body);
                Invoke((Action)(() =>
                {
                    msg.ForeColor = Color.FromArgb(10, 132, 255);
                    msg.Text = "验证码已发送，请查收邮箱";
                    cooldown = 60;
                    cd.Start();
                }));
            }
            catch (Exception ex)
            {
                Invoke((Action)(() =>
                {
                    msg.ForeColor = Color.FromArgb(240, 68, 56);
                    msg.Text = ex.Message;
                    sendBtn.Enabled = true;
                    sendBtn.Text = "获取验证码";
                }));
            }
        });
    }

    void DoRegister()
    {
        string m = mail.Text.Trim();
        string c = code.Text.Trim();
        string n = name.Text.Trim();
        string p = pwd.Text;
        if (m.Length == 0 || c.Length == 0 || n.Length == 0 || p.Length == 0)
        {
            msg.ForeColor = Color.FromArgb(240, 68, 56);
            msg.Text = "四项都要填";
            return;
        }
        msg.ForeColor = Color.FromArgb(138, 144, 153);
        msg.Text = "注册中…";
        ThreadPool.QueueUserWorkItem(_ =>
        {
            try
            {
                var body = new Dictionary<string, object> {
                    { "email", m }, { "code", c }, { "name", n }, { "password", p }
                };
                var d = Api.Call("/api/auth/email/register", "POST", body);
                string token = Api.S(d, "token");
                var user = new Dictionary<string, object>();
                object uo;
                if (d != null && d.TryGetValue("user", out uo)) user = uo as Dictionary<string, object>;

                Invoke((Action)(() =>
                {
                    MessageBox.Show(
                        "注册成功！\n\n你的 TiuTiu号是  #" + Api.S(user, "no") +
                        "\n\n请记住，登录要用它。",
                        "TiuTiu", MessageBoxButtons.OK, MessageBoxIcon.Information);
                    Api.Token = token;
                    Api.Me = user;
                    Close();
                    new MainForm().Show();
                    foreach (Form f in Application.OpenForms)
                        if (f is LoginForm) { f.Hide(); break; }
                }));
            }
            catch (Exception ex)
            {
                Invoke((Action)(() =>
                {
                    msg.ForeColor = Color.FromArgb(240, 68, 56);
                    msg.Text = ex.Message;
                }));
            }
        });
    }
}



static class UpdateCheck
{
    public const string Version = "2.8.0";

    static int CompareVersion(string a, string b)
    {
        string[] pa = a.Split('.'), pb = b.Split('.');
        int n = Math.Max(pa.Length, pb.Length);
        for (int i = 0; i < n; i++)
        {
            int x = 0, y = 0;
            if (i < pa.Length) int.TryParse(pa[i], out x);
            if (i < pb.Length) int.TryParse(pb[i], out y);
            if (x != y) return x < y ? -1 : 1;
        }
        return 0;
    }

    public static void Check(Form owner)
    {
        ThreadPool.QueueUserWorkItem(_ =>
        {
            try
            {
                WebClient wc = new WebClient();
                wc.Headers["User-Agent"] = "TiuTiu-PC";
                string json = wc.DownloadString(Api.Base + "/download/exe.json");
                var js = new JavaScriptSerializer();
                var o = js.Deserialize<Dictionary<string, object>>(json);
                string remote = o != null && o.ContainsKey("version") ? o["version"].ToString() : "";
                if (remote.Length == 0) return;
                if (CompareVersion(remote, Version) <= 0) return;

                owner.BeginInvoke((Action)(() =>
                {
                    DialogResult r = MessageBox.Show(
                        "发现新版本 " + remote + "（当前 " + Version + "）\n\n要现在下载吗？",
                        "TiuTiu 更新", MessageBoxButtons.YesNo, MessageBoxIcon.Information);
                    if (r == DialogResult.Yes)
                        System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo(
                            Api.Base + "/download/TiuTiu.exe") { UseShellExecute = true });
                }));
            }
            catch { }
        });
    }
}

class MainForm : Form
{
    ListBox list = new ListBox();
    Panel head = new Panel();
    Label title = new Label();
    Label sub = new Label();
    FlowLayoutPanel msgs = new FlowLayoutPanel();
    TextBox input = new TextBox();
    Button send = new Button();
    Label meLabel = new Label();
    System.Windows.Forms.Timer timer = new System.Windows.Forms.Timer();
    int curId = 0;
    long lastId = 0;
    bool loading = false;
    string curTitle = "";
    Dictionary<int, List<Dictionary<string, object>>> membersByChat = new Dictionary<int, List<Dictionary<string, object>>>();

    public MainForm()
    {
        Text = "TiuTiu";
        try { Icon = Program.AppIcon(); } catch { }
        ClientSize = new Size(1000, 680);
        MinimumSize = new Size(820, 560);
        StartPosition = FormStartPosition.CenterScreen;
        BackColor = C.Bg;
        ForeColor = Color.FromArgb(232, 234, 237);
        Font = new Font("Microsoft YaHei UI", 9.5f);

        Panel right0 = new Panel();
        right0.Dock = DockStyle.Fill;
        right0.BackColor = C.Bg;
        Controls.Add(right0);

        Panel side = new Panel();
        side.Dock = DockStyle.Left;
        side.Width = 280;
        side.BackColor = C.Side;
        Controls.Add(side);

        meLabel.Dock = DockStyle.Top;
        meLabel.Height = 62;
        meLabel.ForeColor = Color.FromArgb(232, 234, 237);
        meLabel.Font = new Font("Microsoft YaHei UI", 10.5f, FontStyle.Bold);
        meLabel.TextAlign = ContentAlignment.MiddleLeft;
        meLabel.Padding = new Padding(16, 0, 0, 0);
        meLabel.Text = (Api.S(Api.Me, "nickname")) + "   #" + Api.S(Api.Me, "no");
        side.Controls.Add(meLabel);

        list.Dock = DockStyle.Fill;
        list.BorderStyle = BorderStyle.None;
        list.BackColor = Color.FromArgb(18, 21, 26);
        list.ForeColor = Color.FromArgb(232, 234, 237);
        list.ItemHeight = 56;
        list.DrawMode = DrawMode.OwnerDrawFixed;
        list.DrawItem += List_DrawItem;
        list.SelectedIndexChanged += (s, e) => OnPickChat();
        side.Controls.Add(list);
        list.BringToFront();

        Panel right = right0;

        head.Dock = DockStyle.Top;
        head.Height = 56;
        head.BackColor = Color.FromArgb(18, 21, 26);
        right.Controls.Add(head);

        title.Font = new Font("Microsoft YaHei UI", 11f, FontStyle.Bold);
        title.Text = "TiuTiu";
        title.Location = new Point(18, 10);
        title.AutoSize = true;
        head.Controls.Add(title);

        sub.ForeColor = C.Sub;
        sub.Font = new Font("Microsoft YaHei UI", 8.5f);
        sub.Location = new Point(18, 32);
        sub.AutoSize = true;
        head.Controls.Add(sub);

        RoundPanel bar = new RoundPanel();
        bar.Dock = DockStyle.Bottom;
        bar.Height = 74;
        bar.Radius = 0;
        bar.Fill = C.Side;
        right.Controls.Add(bar);

        input.Multiline = true;
        input.Height = 38;
        input.Location = new Point(16, 14);
        input.Anchor = AnchorStyles.Left | AnchorStyles.Right | AnchorStyles.Top;
        input.Width = right.Width - 130;
        input.BackColor = C.Card2;
        input.ForeColor = Color.White;
        input.BorderStyle = BorderStyle.FixedSingle;
        input.Font = new Font("Microsoft YaHei UI", 10f);
        input.KeyDown += (s, e) =>
        {
            if (e.KeyCode == Keys.Enter && !e.Shift) { e.SuppressKeyPress = true; SendText(); }
        };
        bar.Controls.Add(input);

        send.Text = "发送";
        send.FlatStyle = FlatStyle.Flat;
        send.FlatAppearance.BorderSize = 0;
        send.Width = 84;
        send.Height = 38;
        send.Left = right.Width - 100;
        send.Top = 14;
        send.Anchor = AnchorStyles.Right | AnchorStyles.Top;
        send.FlatStyle = FlatStyle.Flat;
        send.FlatAppearance.BorderSize = 0;
        send.BackColor = Color.FromArgb(10, 132, 255);
        send.ForeColor = Color.White;
        send.Font = new Font("Microsoft YaHei UI", 9.5f, FontStyle.Bold);
        send.Click += (s, e) => SendText();
        bar.Controls.Add(send);

        msgs.Dock = DockStyle.Fill;
        msgs.FlowDirection = FlowDirection.TopDown;
        msgs.WrapContents = false;
        msgs.AutoScroll = true;
        msgs.BackColor = C.Bg;
        msgs.Padding = new Padding(12, 10, 12, 10);
        right.Controls.Add(msgs);
        msgs.BringToFront();

        timer.Interval = 1500;
        timer.Tick += (s, e) => Poll();
        timer.Start();

        Shown += (s, e) => { LoadChats(true); UpdateCheck.Check(this); };
    }

    void List_DrawItem(object sender, DrawItemEventArgs e)
    {
        if (e.Index < 0 || e.Index >= list.Items.Count) return;
        ChatItem c = list.Items[e.Index] as ChatItem;
        bool sel = (e.State & DrawItemState.Selected) == DrawItemState.Selected;
        using (SolidBrush bg = new SolidBrush(sel ? Color.FromArgb(31, 36, 44) : C.Side))
            e.Graphics.FillRectangle(bg, e.Bounds);

        Rectangle r = e.Bounds;
        using (SolidBrush av = new SolidBrush(RoundPanel.ColorOf(c.Title)))
            e.Graphics.FillEllipse(av, r.Left + 12, r.Top + 12, 34, 34);
        using (Font f = new Font("Microsoft YaHei UI", 10, FontStyle.Bold))
        using (SolidBrush b = new SolidBrush(Color.White))
        {
            string initial = string.IsNullOrEmpty(c.Title) ? "?" : c.Title.Substring(0, 1);
            SizeF sz = e.Graphics.MeasureString(initial, f);
            e.Graphics.DrawString(initial, f, b, r.Left + 28 - sz.Width / 2, r.Top + 26 - sz.Height / 2);
        }

        using (Font f = new Font("Microsoft YaHei UI", 9.5f, FontStyle.Bold))
        using (SolidBrush b = new SolidBrush(C.Text))
            e.Graphics.DrawString(c.Title, f, b, r.Left + 56, r.Top + 9);

        using (Font f = new Font("Microsoft YaHei UI", 8.5f))
        using (SolidBrush b = new SolidBrush(C.Sub))
            e.Graphics.DrawString(c.Preview, f, b, r.Left + 56, r.Top + 31);

        using (Font f = new Font("Microsoft YaHei UI", 8f))
        using (SolidBrush b = new SolidBrush(Color.FromArgb(92, 98, 107)))
            e.Graphics.DrawString(c.Time, f, b, r.Right - 52, r.Top + 10);
    }

    void LoadChats(bool reset)
    {
        ThreadPool.QueueUserWorkItem(_ =>
        {
            try
            {
                Program.Log("开始加载会话");
                List<object> arr = Api.CallList("/api/chats");
                Program.Log("接口返回 " + arr.Count + " 条");
                List<ChatItem> items = new List<ChatItem>();
                foreach (object o in arr)
                {
                    Dictionary<string, object> c = o as Dictionary<string, object>;
                    if (c == null) continue;
                    ChatItem it = new ChatItem();
                    it.Id = Api.I(c, "id");
                    it.Title = Api.S(c, "title");
                    it.Type = Api.S(c, "type");
                    object mem = null;
                    List<object> memList = Api.ToList(mem);
                    if (memList.Count > 0)
                    {
                        it.Members = memList.Count;
                        List<Dictionary<string, object>> ml = new List<Dictionary<string, object>>();
                        foreach (object m in memList)
                        {
                            Dictionary<string, object> md = m as Dictionary<string, object>;
                            if (md != null) ml.Add(md);
                        }
                        membersByChat[it.Id] = ml;
                    }
                    object last;
                    if (c.TryGetValue("last", out last) && last != null)
                    {
                        Dictionary<string, object> lm = last as Dictionary<string, object>;
                        string t = Api.S(lm, "type");
                        string content = Api.S(lm, "content");
                        it.Preview = t == "image" ? "[图片]" : t == "sticker" ? "[表情]"
                            : t == "file" ? "[文件] " + content : content;
                        long ts = Api.L(lm, "created_at");
                        if (ts > 0)
                            it.Time = DateTimeOffset.FromUnixTimeSeconds(ts).ToLocalTime().ToString("HH:mm");
                    }
                    items.Add(it);
                }
                Invoke((Action)(() =>
                {
                    int keep = list.SelectedIndex;
                    list.BeginUpdate();
                    list.Items.Clear();
                    foreach (ChatItem it in items) list.Items.Add(it);
                    list.EndUpdate();
                    if (keep >= 0 && keep < list.Items.Count) list.SelectedIndex = keep;
                    else if (list.Items.Count > 0 && curId == 0) list.SelectedIndex = 0;
                    Program.Log("会话数: " + list.Items.Count);
                }));
            }
            catch (Exception ex) { Program.Log("加载会话失败: " + ex); }
        });
    }

    void OnPickChat()
    {
        ChatItem c = list.SelectedItem as ChatItem;
        if (c == null) return;
        if (c.Id == curId) return;
        curId = c.Id;
        curTitle = c.Title;
        lastId = 0;
        title.Text = c.Title;
        sub.Text = c.Type == "group" ? c.Members + " 人" : "";
        msgs.Controls.Clear();
        LoadMessages();
    }

    void LoadMessages()
    {
        if (curId == 0) return;
        int cid = curId;
        long after = lastId;
        ThreadPool.QueueUserWorkItem(_ =>
        {
            try
            {
                List<object> arr = Api.CallList("/api/chats/" + cid + "/messages?after_id=" + after + "&limit=100");
                if (arr.Count == 0) return;
                Invoke((Action)(() =>
                {
                    if (cid != curId) return;
                    msgs.SuspendLayout();
                    foreach (object o in arr)
                    {
                        Dictionary<string, object> m = o as Dictionary<string, object>;
                        if (m == null) continue;
                        long id = Api.L(m, "id");
                        if (id <= lastId) continue;
                        lastId = id;
                        AddMessage(m);
                    }
                    msgs.ResumeLayout();
                    if (msgs.Controls.Count > 0) msgs.ScrollControlIntoView(msgs.Controls[msgs.Controls.Count - 1]);
                    Program.Log("消息数: " + msgs.Controls.Count);
                }));
            }
            catch (Exception ex) { Program.Log("加载消息失败: " + ex); }
        });
    }

    void AddMessage(Dictionary<string, object> m)
    {
        string type = Api.S(m, "type");
        if (type == "system" || type == "recalled")
        {
            Label sys = new Label();
            sys.Text = Api.S(m, "content");
            sys.ForeColor = Color.FromArgb(154, 160, 168);
            sys.Font = new Font("Microsoft YaHei UI", 8.5f);
            sys.AutoSize = true;
            sys.Margin = new Padding(0, 8, 0, 8);
            msgs.Controls.Add(sys);
            return;
        }

        bool mine = Api.I(m, "sender_id") == Api.I(Api.Me, "id");
        string who = Api.S(m, "sender_nick");
        if (string.IsNullOrEmpty(who))
        {
            List<Dictionary<string, object>> ml;
            if (membersByChat.TryGetValue(curId, out ml))
                foreach (Dictionary<string, object> u in ml)
                    if (Api.I(u, "id") == Api.I(m, "sender_id")) { who = Api.S(u, "nickname"); break; }
        }

        Panel row = new Panel();
        row.AutoSize = true;
        row.MaximumSize = new Size(560, 0);
        row.Margin = new Padding(0, 4, 0, 4);

        string t = Api.S(m, "type");
        string body = t == "image" ? "[图片]" : t == "sticker" ? "[表情]"
            : t == "file" ? "[文件] " + Api.S(m, "content") : Api.S(m, "content");

        Font bodyFont = new Font("Microsoft YaHei UI", 10f);
        Size textSize = TextRenderer.MeasureText(body, bodyFont,
            new Size(460, 2000), TextFormatFlags.WordBreak | TextFormatFlags.TextBoxControl);

        Label txt = new Label();
        txt.AutoSize = false;
        txt.Text = body;
        txt.Font = bodyFont;
        txt.ForeColor = mine ? Color.White : C.Text;
        txt.BackColor = Color.Transparent;
        txt.Bounds = new Rectangle(13, 9, textSize.Width + 2, textSize.Height + 2);

        RoundPanel bubble = new RoundPanel();
        bubble.Radius = 12;
        bubble.Fill = mine ? C.Mine : C.Other;
        bubble.Size = new Size(textSize.Width + 26, textSize.Height + 18);
        bubble.Controls.Add(txt);

        row.Controls.Clear();
        row.AutoSize = false;
        row.Size = bubble.Size;

        if (!mine && curTitle.Length > 0 && sub.Text.EndsWith("人"))
        {
            Label nm = new Label();
            nm.Text = string.IsNullOrEmpty(who) ? "成员" : who;
            nm.AutoSize = true;
            nm.Font = new Font("Microsoft YaHei UI", 8f);
            nm.ForeColor = C.Sub;
            nm.Location = new Point(14, 0);

            bubble.Location = new Point(14, 18);
            row.Size = new Size(bubble.Width + 14, bubble.Height + 18);
            row.Controls.Add(nm);
        }
        row.Controls.Add(bubble);

        msgs.Controls.Add(row);
    }

    void SendText()
    {
        string text = input.Text.Trim();
        if (text.Length == 0 || curId == 0) return;
        input.Text = "";
        int cid = curId;
        ThreadPool.QueueUserWorkItem(_ =>
        {
            try
            {
                var body = new Dictionary<string, object> { { "type", "text" }, { "content", text } };
                Api.Call("/api/chats/" + cid + "/messages", "POST", body);
                Invoke((Action)(() => { LoadMessages(); LoadChats(false); }));
            }
            catch (Exception ex)
            {
                Invoke((Action)(() => MessageBox.Show("发送失败：" + ex.Message)));
            }
        });
    }

    void Poll()
    {
        if (loading) return;
        loading = true;
        try
        {
            LoadChats(false);
            if (curId != 0) LoadMessages();
        }
        finally { loading = false; }
    }

    protected override void OnFormClosed(FormClosedEventArgs e)
    {
        if (Application.OpenForms.Count == 0) Application.Exit();
        base.OnFormClosed(e);
    }
}

/// 圆角容器
class RoundPanel : Panel
{
    public int Radius = 12;
    public Color Fill = Color.FromArgb(35, 40, 48);
    protected override void OnPaint(PaintEventArgs e)
    {
        e.Graphics.SmoothingMode = System.Drawing.Drawing2D.SmoothingMode.AntiAlias;
        Rectangle r = new Rectangle(0, 0, Width - 1, Height - 1);
        using (var path = Rounded(r, Radius))
        using (var b = new SolidBrush(Fill))
            e.Graphics.FillPath(b, path);
        base.OnPaint(e);
    }

    public static System.Drawing.Drawing2D.GraphicsPath Rounded(Rectangle r, int radius)
    {
        var path = new System.Drawing.Drawing2D.GraphicsPath();
        int d = radius * 2;
        if (d <= 0) { path.AddRectangle(r); return path; }
        path.AddArc(r.X, r.Y, d, d, 180, 90);
        path.AddArc(r.Right - d, r.Y, d, d, 270, 90);
        path.AddArc(r.Right - d, r.Bottom - d, d, d, 0, 90);
        path.AddArc(r.X, r.Bottom - d, d, d, 90, 90);
        path.CloseFigure();
        return path;
    }

    public static Color ColorOf(string name)
    {
        int h = 0;
        if (name != null) foreach (char c in name) h = (h * 31 + c) & 0x7fffffff;
        Color[] pal = {
            Color.FromArgb(64, 132, 220), Color.FromArgb(72, 176, 140),
            Color.FromArgb(196, 120, 90), Color.FromArgb(150, 118, 214),
            Color.FromArgb(210, 140, 90), Color.FromArgb(90, 160, 210)
        };
        return pal[h % pal.Length];
    }
}

/// 圆角按钮
class RoundButton : Button
{
    public int Radius = 16;
    public Color Fill = Color.FromArgb(10, 132, 255);
    protected override void OnPaint(PaintEventArgs e)
    {
        e.Graphics.SmoothingMode = System.Drawing.Drawing2D.SmoothingMode.AntiAlias;
        Rectangle r = new Rectangle(0, 0, Width - 1, Height - 1);
        using (var path = RoundPanel.Rounded(r, Radius))
        using (var b = new SolidBrush(Fill))
            e.Graphics.FillPath(b, path);
        TextRenderer.DrawText(e.Graphics, Text, Font, r, ForeColor,
            TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter);
    }
}
