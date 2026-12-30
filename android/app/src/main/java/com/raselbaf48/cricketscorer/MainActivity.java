package com.raselbaf48.cricketscorer;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.provider.MediaStore;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebViewClient;
import java.io.File;
import java.io.FileOutputStream;
public class MainActivity extends Activity {
    private WebView web;
    private ValueCallback<Uri[]> fileCallback;
    private static final int FILE_REQ=1001;
    private int lastKbCss=-1;
    public class Bridge {
        @JavascriptInterface public int getVersionCode(){ return 11; }
        @JavascriptInterface public void shareText(String title,String text){
            runOnUiThread(()->{
                Intent intent=new Intent(Intent.ACTION_SEND);
                intent.setType("text/plain");
                intent.putExtra(Intent.EXTRA_SUBJECT,title);
                intent.putExtra(Intent.EXTRA_TEXT,text);
                startActivity(Intent.createChooser(intent,title));
            });
        }
        @JavascriptInterface public boolean isNativePlatform(){ return true; }
        @JavascriptInterface public void downloadAndInstall(String url){
            String full = url.startsWith("http") ? url : "https://cricket-scorer-baf.pages.dev" + url;
            DownloadManager dm=(DownloadManager)getSystemService(Context.DOWNLOAD_SERVICE);
            DownloadManager.Request req=new DownloadManager.Request(Uri.parse(full));
            req.setTitle("Cricket Scorer update");
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,"CricketScorer.apk");
            dm.enqueue(req);
        }
    }
    @Override protected void onCreate(Bundle s){
        super.onCreate(s);
        web=new WebView(this);
        WebSettings ws=web.getSettings();
        ws.setJavaScriptEnabled(true); ws.setDomStorageEnabled(true);
        web.setVerticalScrollBarEnabled(false); web.setHorizontalScrollBarEnabled(false);
        web.addJavascriptInterface(new Bridge(),"CricketScorerDownloader");
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams params){
                if(fileCallback!=null)fileCallback.onReceiveValue(null);
                fileCallback=cb;
                try{
                    Intent intent;
                    if(params.isCaptureEnabled()){
                        intent=new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                    }else{
                        intent=params.createIntent();
                        intent.addCategory(Intent.CATEGORY_OPENABLE);
                    }
                    startActivityForResult(intent,FILE_REQ);
                }catch(Exception e){
                    fileCallback=null;cb.onReceiveValue(null);return false;
                }
                return true;
            }
        });
        web.setOnApplyWindowInsetsListener((v,insets)->{
            int top=insets.getSystemWindowInsetTop();
            int bottom=insets.getSystemWindowInsetBottom();
            v.setPadding(0,top,0,bottom);
            int imeBottom;
            if(Build.VERSION.SDK_INT>=30){
                imeBottom=insets.getInsets(WindowInsets.Type.ime()).bottom
                    -insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
            }else{
                int navId=getResources().getIdentifier("navigation_bar_height","dimen","android");
                int nav=navId>0?getResources().getDimensionPixelSize(navId):0;
                imeBottom=bottom-nav;
            }
            if(imeBottom<0)imeBottom=0;
            float density=getResources().getDisplayMetrics().density;
            int kbCss=Math.round(imeBottom/density);
            if(kbCss!=lastKbCss){
                lastKbCss=kbCss;
                web.evaluateJavascript(
                    "document.documentElement.style.setProperty('--kb','"+kbCss+"px')",null);
            }
            return insets;
        });
        setContentView(web);
        web.clearCache(true);
        web.loadUrl("https://cricket-scorer-baf.pages.dev/");
    }
    @Override protected void onActivityResult(int req,int res,Intent data){
        super.onActivityResult(req,res,data);
        if(req!=FILE_REQ||fileCallback==null)return;
        Uri[] result=null;
        if(res==RESULT_OK&&data!=null){
            if(data.getData()!=null){
                result=new Uri[]{data.getData()};
            }else if(data.getClipData()!=null&&data.getClipData().getItemCount()>0){
                result=new Uri[data.getClipData().getItemCount()];
                for(int i=0;i<result.length;i++)result[i]=data.getClipData().getItemAt(i).getUri();
            }else if(data.getExtras()!=null&&data.getExtras().get("data") instanceof Bitmap){
                try{
                    File f=new File(getCacheDir(),"photo_"+System.currentTimeMillis()+".jpg");
                    FileOutputStream out=new FileOutputStream(f);
                    ((Bitmap)data.getExtras().get("data")).compress(Bitmap.CompressFormat.JPEG,90,out);
                    out.close();
                    result=new Uri[]{Uri.fromFile(f)};
                }catch(Exception e){ result=null; }
            }
        }
        fileCallback.onReceiveValue(result);
        fileCallback=null;
    }
    @Override public void onBackPressed(){ if(web!=null&&web.canGoBack())web.goBack(); else super.onBackPressed(); }
}
