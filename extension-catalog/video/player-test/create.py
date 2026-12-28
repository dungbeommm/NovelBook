from pathlib import Path
import subprocess,json,hashlib,concurrent.futures
root=Path(__file__).resolve().parent
(root/'hls').mkdir(exist_ok=True)
font='/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'
items=[('landscape-60',640,360,60,'16:9'),('portrait-30',360,640,30,'9:16'),('classic-30',480,360,30,'4:3'),('square-30',360,360,30,'1:1')]
def make(item):
 name,w,h,fps,ratio=item
 # Original synthetic silent diagnostic clip with visible outer edges,
 # square reference, moving marker and frame counter. No source media.
 vf=(','.join([
  'drawgrid=w=40:h=40:t=1:color=white@0.25',
  'drawbox=x=2:y=2:w=iw-4:h=ih-4:t=4:color=yellow',
  'drawbox=x=(iw-100)/2:y=(ih-100)/2:w=100:h=100:t=3:color=cyan',
  f'drawtext=fontfile={font}:text=PLAYER TEST  {w}x{h}:fontsize=24:fontcolor=white:x=14:y=16',
  f'drawtext=fontfile={font}:text={ratio.replace(":","x")}  {fps} fps:fontsize=20:fontcolor=yellow:x=14:y=48',
  f'drawtext=fontfile={font}:text=FRAME %{{n}}:fontsize=22:fontcolor=white:x=14:y=h-38',
  f'drawtext=fontfile={font}:text=O:fontsize=34:fontcolor=lime:x=20+mod(t*110\\,w-tw-40):y=h*0.72',
  'setsar=1']))
 cmd=['ffmpeg','-hide_banner','-loglevel','error','-y','-f','lavfi','-i',f'color=c=0x17334f:s={w}x{h}:r={fps}:d=12','-vf',vf,'-an','-c:v','libx264','-preset','fast','-crf','29','-profile:v','baseline','-pix_fmt','yuv420p','-g',str(fps*2),'-keyint_min',str(fps*2),'-sc_threshold','0','-movflags','+faststart','-threads','2',str(root/(name+'.mp4'))]
 subprocess.run(cmd,check=True)
 p=root/(name+'.mp4'); probe=json.loads(subprocess.run(['ffprobe','-v','error','-show_streams','-show_format','-of','json',str(p)],capture_output=True,check=True).stdout)
 v=probe['streams'];assert len(v)==1 and v[0]['codec_name']=='h264' and v[0]['width']==w and v[0]['height']==h and v[0]['r_frame_rate']==f'{fps}/1' and v[0]['sample_aspect_ratio']=='1:1' and abs(float(probe['format']['duration'])-12.0)<0.1
 return name,p.stat().st_size,hashlib.sha256(p.read_bytes()).hexdigest(),w,h,fps
with concurrent.futures.ThreadPoolExecutor(4) as pool:
 for r in pool.map(make,items):print(r,flush=True)
# Remux the same 16:9 / 60fps clip into HLS, using explicit relative segment paths.
subprocess.run(['ffmpeg','-hide_banner','-loglevel','error','-y','-i',str(root/'landscape-60.mp4'),'-map','0:v','-c','copy','-hls_time','4','-hls_playlist_type','vod','-hls_list_size','0','-hls_segment_filename',str(root/'hls'/'seg-%02d.ts'),str(root/'hls'/'index.m3u8')],check=True)
playlist=(root/'hls'/'index.m3u8').read_text();print(playlist,flush=True)
for f in sorted((root/'hls').iterdir()):print(f.name,f.stat().st_size,hashlib.sha256(f.read_bytes()).hexdigest(),flush=True)
