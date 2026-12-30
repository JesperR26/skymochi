// Pretends to be Spotify in the media controls of Windows, for WindowsPlayerTest. Skip and previous move through three songs.
using System.Runtime.InteropServices;
using Windows.Media;
using Windows.Media.Playback;
using Windows.Storage.Streams;

[DllImport("shell32.dll", CharSet = CharSet.Unicode, PreserveSig = false)]
static extern void SetCurrentProcessExplicitAppUserModelID(string id);

SetCurrentProcessExplicitAppUserModelID("Spotify.exe");
byte[] cover = File.ReadAllBytes(args[0]);
string[] titles = { "First Song", "Señorita ♪", "Third Song" };
int song = 0;
bool playing = true;
DateTime started = DateTime.UtcNow.AddSeconds(-30);
TimeSpan stoppedAt = TimeSpan.Zero;

var player = new MediaPlayer();
player.CommandManager.IsEnabled = false;
var controls = player.SystemMediaTransportControls;
controls.IsEnabled = controls.IsPlayEnabled = controls.IsPauseEnabled = controls.IsNextEnabled = controls.IsPreviousEnabled = true;

void Show()
{
	var d = controls.DisplayUpdater;
	d.Type = MediaPlaybackType.Music;
	d.MusicProperties.Title = titles[song];
	d.MusicProperties.Artist = "The Testers";
	d.MusicProperties.AlbumTitle = "Test Album";
	var stream = new InMemoryRandomAccessStream();
	stream.WriteAsync(System.Runtime.InteropServices.WindowsRuntime.WindowsRuntimeBufferExtensions.AsBuffer(cover)).AsTask().Wait();
	stream.Seek(0);
	d.Thumbnail = RandomAccessStreamReference.CreateFromStream(stream);
	d.Update();
	Timeline();
}

void Timeline()
{
	controls.PlaybackStatus = playing ? MediaPlaybackStatus.Playing : MediaPlaybackStatus.Paused;
	controls.UpdateTimelineProperties(new SystemMediaTransportControlsTimelineProperties
	{
		StartTime = TimeSpan.Zero, MinSeekTime = TimeSpan.Zero,
		EndTime = TimeSpan.FromSeconds(200), MaxSeekTime = TimeSpan.FromSeconds(200),
		Position = playing ? DateTime.UtcNow - started : stoppedAt
	});
}

controls.ButtonPressed += (s, e) =>
{
	Console.WriteLine("pressed " + e.Button);
	switch (e.Button)
	{
		case SystemMediaTransportControlsButton.Next: song = (song + 1) % 3; started = DateTime.UtcNow; Show(); break;
		case SystemMediaTransportControlsButton.Previous: song = (song + 2) % 3; started = DateTime.UtcNow; Show(); break;
		case SystemMediaTransportControlsButton.Pause: stoppedAt = DateTime.UtcNow - started; playing = false; Timeline(); break;
		case SystemMediaTransportControlsButton.Play: started = DateTime.UtcNow - stoppedAt; playing = true; Timeline(); break;
	}
};
Show();
Console.WriteLine("ready");
Thread.Sleep(TimeSpan.FromSeconds(args.Length > 1 ? int.Parse(args[1]) : 120));
