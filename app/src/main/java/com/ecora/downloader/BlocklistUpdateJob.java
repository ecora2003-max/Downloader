package com.ecora.downloader;

import android.app.job.*;
import android.content.ComponentName;
import android.content.Context;
import android.net.Network;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import java.util.HashMap;

/** Daily persisted Android job and a network-constrained catch-up job on app launch. */
public final class BlocklistUpdateJob extends JobService {
    private static final int DAILY=19420, CATCHUP=19421;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final HashMap<Integer,Run> jobs=new HashMap<>();
    private static final class Run{
        final BlocklistUpdater.Cancellation token=new BlocklistUpdater.Cancellation();
    }
    static void schedule(Context c,boolean catchup){
        JobScheduler scheduler=c.getSystemService(JobScheduler.class);if(scheduler==null)return;
        try{
            if(!BlocklistUpdater.automatic(c)){scheduler.cancel(DAILY);scheduler.cancel(CATCHUP);return;}
            ComponentName service=new ComponentName(c,BlocklistUpdateJob.class);
            if(scheduler.getPendingJob(DAILY)==null){
                JobInfo daily=new JobInfo.Builder(DAILY,service).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(BlocklistSnapshot.DAY).setPersisted(true)
                    .setBackoffCriteria(BlocklistSnapshot.RETRY,JobInfo.BACKOFF_POLICY_EXPONENTIAL).build();
                if(scheduler.schedule(daily)!=JobScheduler.RESULT_SUCCESS)Log.w("DownloaderBlocklists","Daily scheduling rejected");
            }
            if(catchup&&BlocklistUpdater.needsCatchup(c)&&scheduler.getPendingJob(CATCHUP)==null){
                JobInfo once=new JobInfo.Builder(CATCHUP,service).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true).setBackoffCriteria(BlocklistSnapshot.RETRY,JobInfo.BACKOFF_POLICY_EXPONENTIAL).build();
                if(scheduler.schedule(once)!=JobScheduler.RESULT_SUCCESS)Log.w("DownloaderBlocklists","Catch-up scheduling rejected");
            }
        }catch(RuntimeException e){Log.w("DownloaderBlocklists","Scheduling failed",e);}
    }
    @Override public boolean onStartJob(JobParameters params){
        if(!BlocklistUpdater.automatic(this))return false;
        int id=params.getJobId();Run run=new Run();jobs.put(id,run);
        Network network=Build.VERSION.SDK_INT>=28?params.getNetwork():null;
        Context c=getApplicationContext();
        new Thread(()->{
            BlocklistUpdater.Result result=BlocklistUpdater.refresh(c,network,run.token,false);
            main.post(()->{
                if(jobs.get(id)!=run)return;
                jobs.remove(id);
                boolean retry=BlocklistUpdater.automatic(c)&&(result==BlocklistUpdater.Result.FAILED||result==BlocklistUpdater.Result.BUSY);
                jobFinished(params,retry);
            });
        },"BlocklistJob").start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters params){
        Run run=jobs.remove(params.getJobId());if(run!=null)run.token.cancel();
        return BlocklistUpdater.automatic(this);
    }
    @Override public void onDestroy(){
        for(Run run:jobs.values())run.token.cancel();jobs.clear();super.onDestroy();
    }
}
