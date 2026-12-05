package com.acerting.jibwing;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.BitmapFactory;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import org.json.JSONObject;

/** The companion screen's views, drawn from one state snapshot; behavior stays in MainActivity. */
final class CompanionScreen {
    /** Everything the screen shows about a session, read once per refresh. */
    static final class State {
        boolean active,ready,talking,controlsReady,canRecord,usb,cameraLate;
        /** During a conversation: whether it may send Pocket pictures now, as the session holds it. */
        boolean vision,pocketCoaching;
        boolean showPreview=true;
        String voicePhase="off",name="",message="";
        JSONObject camera;byte[] preview;double maxMinutes;
        /** The brain chosen for the next conversation, or holding the current one; null before the server offers any,
         *  or while the one picked is no longer offered ({@code missingBrain} names it). */
        Gateway.Brain brain;
        /** Whether the server's brains are known: offered now, or kept from the last connection to it. */
        boolean brainsKnown;
        String missingBrain;
        /** The Settings page instead of the main one; the Advanced interface also shows the settings below the
         *  main controls. */
        boolean settingsPage,advanced;
        /** What Connect will use: the Pocket's Bluetooth address, the paired server's host (null when not paired)
         *  and whether its token is complete. */
        String address="",serverHost;
        boolean tokenReady;
        /** The AI's language (a code or auto) and the custom instructions with the server's verdict on them. */
        String aiLanguage=AiPreferences.AUTO,custom="",customReason="";
        AiPreferences.Status customStatus=AiPreferences.Status.UNCHECKED;
    }

    /** One brain row: in the setup panel (chosen ahead, even offline) or in a session. */
    private static final class BrainRow {
        final View row,chevron;final TextView label,detail;
        BrainRow(View row){this.row=row;chevron=row.findViewById(R.id.brainChevron);label=row.findViewById(R.id.brainLabel);detail=row.findViewById(R.id.brainDetail);}
        void show(State state) {
            row.setEnabled(!state.talking&&state.brainsKnown);
            chevron.setVisibility(state.talking||!state.brainsKnown?View.INVISIBLE:View.VISIBLE);
            android.content.Context context=row.getContext();
            label.setText(state.brain!=null?state.brain.label:state.missingBrain!=null?state.missingBrain:context.getString(R.string.brain_default));
            detail.setText(state.brain!=null?state.brain.detail:context.getString(state.missingBrain!=null?R.string.brain_missing:R.string.brain_unknown));
        }
    }

    private final Activity activity;
    final TextView link,message,manualToggle,inputValue,outputValue,refresh;
    final EditText url,token,address;
    final Button importPairing,forgetPairing,scan,connect,talk,disconnect;
    final Switch cellular,vision,pocketCoaching,phoneCameras,commandHeadset,commandConfirmation,keepScreenOn;
    final Spinner authorizationDuration;
    final View modeUsb,modeWifi,inputRoute,outputRoute,brain,setupBrain,record;
    final View back,settingsButton,modeSimple,modeAdvanced,pocketRow,serverRow,audioRow,pocketSection,serverSection,audioSection;
    final View aiLanguageRow,customInstructionsRow;
    private final TextView aiLanguageValue,customInstructionsValue,customInstructionsStatus;
    final CameraStick stick;final ScrollView scroll;final Viewfinder viewfinder;final ImageButton previewToggle;
    private final View setup,session,wifiRow,manual,recordMark;
    private final View mainControls,appSettings,settingsSections,summaryRows,coachingGroup,cameraSection;
    private final BrainRow sessionBrainRow,setupBrainRow;
    private final TextView placeholder,visionValue,rec,battery,storage,freshness,modeNote,wifiNote,serverTitle,serverDetail,voiceTitle,voiceDetail,recordLabel;
    private final TextView title,summaryTitle,pocketDetail,serverSummary,audioDetail,welcomeTitle,welcomeDetail;
    private final View welcome,hiddenScene,hiddenLabel;
    private final ImageView preview,pocketIcon;private final CompanionOrb orb,welcomeOrb;
    private byte[] shown;private long shownAt;

    CompanionScreen(Activity activity) {
        this.activity=activity;activity.setContentView(R.layout.activity_main);
        link=find(R.id.link);message=find(R.id.message);viewfinder=find(R.id.viewfinder);preview=find(R.id.preview);
        placeholder=find(R.id.placeholder);previewToggle=find(R.id.previewToggle);
        hiddenScene=find(R.id.hiddenScene);hiddenLabel=find(R.id.hiddenLabel);
        phoneCameras=find(R.id.phoneCameras);
        back=find(R.id.back);title=find(R.id.title);settingsButton=find(R.id.settingsButton);scroll=find(R.id.scroll);
        mainControls=find(R.id.mainControls);appSettings=find(R.id.appSettings);settingsSections=find(R.id.settingsSections);
        modeSimple=find(R.id.modeSimple);modeAdvanced=find(R.id.modeAdvanced);keepScreenOn=find(R.id.keepScreenOn);
        welcome=find(R.id.welcome);welcomeOrb=find(R.id.welcomeOrb);welcomeTitle=find(R.id.welcomeTitle);welcomeDetail=find(R.id.welcomeDetail);
        summaryTitle=find(R.id.summaryTitle);summaryRows=find(R.id.summaryRows);
        pocketRow=find(R.id.pocketRow);pocketIcon=find(R.id.pocketIcon);pocketDetail=find(R.id.pocketDetail);
        serverRow=find(R.id.serverRow);serverSummary=find(R.id.serverSummary);
        audioRow=find(R.id.audioRow);audioDetail=find(R.id.audioDetail);
        pocketSection=find(R.id.pocketSection);serverSection=find(R.id.serverSection);audioSection=find(R.id.audioSection);
        coachingGroup=find(R.id.coachingGroup);cameraSection=find(R.id.cameraSection);
        aiLanguageRow=find(R.id.aiLanguageRow);aiLanguageValue=find(R.id.aiLanguageValue);
        customInstructionsRow=find(R.id.customInstructionsRow);customInstructionsValue=find(R.id.customInstructionsValue);
        customInstructionsStatus=find(R.id.customInstructionsStatus);
        // TalkBack announces the page that appears.
        mainControls.setAccessibilityPaneTitle(activity.getString(R.string.app_name));
        appSettings.setAccessibilityPaneTitle(activity.getString(R.string.settings));
        rec=find(R.id.rec);battery=find(R.id.battery);storage=find(R.id.storage);freshness=find(R.id.freshness);
        setup=find(R.id.setup);session=find(R.id.session);
        modeUsb=find(R.id.modeUsb);modeWifi=find(R.id.modeWifi);modeNote=find(R.id.modeNote);wifiRow=find(R.id.wifiRow);wifiNote=find(R.id.wifiNote);
        address=find(R.id.address);scan=find(R.id.scan);
        serverTitle=find(R.id.serverTitle);serverDetail=find(R.id.serverDetail);importPairing=find(R.id.importPairing);forgetPairing=find(R.id.forgetPairing);
        manualToggle=find(R.id.manualToggle);manual=find(R.id.manual);url=find(R.id.url);token=find(R.id.token);
        inputRoute=find(R.id.inputRoute);inputValue=find(R.id.inputValue);outputRoute=find(R.id.outputRoute);outputValue=find(R.id.outputValue);
        cellular=find(R.id.cellular);connect=find(R.id.connect);
        commandHeadset=find(R.id.commandHeadset);commandConfirmation=find(R.id.commandConfirmation);authorizationDuration=find(R.id.authorizationDuration);
        orb=find(R.id.orb);voiceTitle=find(R.id.voiceTitle);voiceDetail=find(R.id.voiceDetail);vision=find(R.id.vision);visionValue=find(R.id.visionValue);talk=find(R.id.talk);
        pocketCoaching=find(R.id.pocketCoaching);
        brain=find(R.id.brain);setupBrain=find(R.id.setupBrain);
        sessionBrainRow=new BrainRow(brain);setupBrainRow=new BrainRow(setupBrain);
        stick=find(R.id.stick);
        record=find(R.id.record);recordMark=find(R.id.recordMark);recordLabel=find(R.id.recordLabel);refresh=find(R.id.refresh);disconnect=find(R.id.disconnect);
        // A window wider than tall (landscape, split screen) has no room for the view above the stick: it goes beside it.
        // Android recreates the activity when that changes.
        if(activity.getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE)besideControls();
    }

    private void besideControls() {
        LinearLayout body=find(R.id.body);body.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams picture=(LinearLayout.LayoutParams)viewfinder.getLayoutParams();
        // Level with the camera card beside it, whose top margin keeps it off the picture in portrait.
        picture.width=0;picture.weight=1;picture.setMarginEnd(0);picture.topMargin=((ViewGroup.MarginLayoutParams)cameraSection.getLayoutParams()).topMargin;
        viewfinder.setLayoutParams(picture);
        LinearLayout.LayoutParams controls=(LinearLayout.LayoutParams)scroll.getLayoutParams();
        controls.width=0;controls.height=LinearLayout.LayoutParams.MATCH_PARENT;scroll.setLayoutParams(controls);
    }

    @SuppressWarnings("unchecked") private <T extends View> T find(int id){return (T)activity.findViewById(id);}
    private int color(int id){return activity.getColor(id);}
    private String string(int id){return activity.getString(id);}
    private String string(int id,Object... args){return activity.getString(id,args);}
    private int dp(int value){return Math.round(value*activity.getResources().getDisplayMetrics().density);}

    // Setup panel, shown while no session is active.

    void pairing(String host) {
        serverTitle.setText(host==null?R.string.server_unpaired:R.string.server_paired);
        serverDetail.setText(host==null?string(R.string.server_import_detail):host);
        importPairing.setText(host==null?R.string.import_pairing:R.string.replace_pairing);
        forgetPairing.setVisibility(host==null?View.GONE:View.VISIBLE);
    }

    void manual(boolean shown) {
        manual.setVisibility(shown?View.VISIBLE:View.GONE);
        manualToggle.setText(shown?R.string.hide_manual:R.string.manual_pairing);
    }

    void mode(boolean usb,boolean wifiNeedsSeparateInternet) {
        modeUsb.setSelected(usb);modeWifi.setSelected(!usb);
        wifiRow.setVisibility(usb?View.GONE:View.VISIBLE);
        modeNote.setText(usb?R.string.mode_note_usb:R.string.mode_note_wifi);
        wifiNote.setText(R.string.wifi_note);
        wifiNote.setVisibility(!usb&&wifiNeedsSeparateInternet?View.VISIBLE:View.GONE);
    }

    // Everything that follows a session.

    void render(State state) {
        pages(state);summary(state);audio(state);ai(state);
        commandHeadset.setEnabled(!state.talking);commandConfirmation.setEnabled(!state.talking);
        authorizationDuration.setEnabled(!state.talking&&commandConfirmation.isChecked());
        setup.setVisibility(state.active?View.GONE:View.VISIBLE);
        phoneCameras.setEnabled(!state.active);
        session.setVisibility(state.active?View.VISIBLE:View.GONE);
        // Until the Pocket answers the camera controls stay hidden, so Cancel is within reach.
        cameraSection.setVisibility(state.ready?View.VISIBLE:View.GONE);
        disconnect.setText(state.ready?R.string.disconnect:R.string.cancel);
        String transport=state.usb?"USB":string(R.string.mode_wifi);
        if(!state.active)pill(link,string(R.string.link_offline),R.color.text_tertiary);
        else if(!state.ready)pill(link,string(R.string.link_connecting),R.color.accent);
        else if(state.cameraLate)pill(link,string(R.string.link_late,transport),R.color.warning);
        else pill(link,string(R.string.link_live,transport),R.color.live);
        message.setText(state.message);
        message.setVisibility(state.message==null||state.message.isBlank()?View.GONE:View.VISIBLE);
        picture(state);camera(state);voice(state);
        // The stick turns the camera from this phone; its small steps wait for the previous command.
        stick.setEnabled(state.ready);stick.invalidate();refresh.setEnabled(state.controlsReady&&state.showPreview);
    }

    /** The main page or Settings; the Advanced interface also lists the settings below the main controls. The Pocket
     *  and the server are chosen only while disconnected. */
    private void pages(State state) {
        mainControls.setVisibility(state.settingsPage?View.GONE:View.VISIBLE);
        appSettings.setVisibility(state.settingsPage?View.VISIBLE:View.GONE);
        settingsSections.setVisibility(state.settingsPage||state.advanced?View.VISIBLE:View.GONE);
        pocketSection.setVisibility(state.active?View.GONE:View.VISIBLE);
        serverSection.setVisibility(state.active?View.GONE:View.VISIBLE);
        back.setVisibility(state.settingsPage?View.VISIBLE:View.GONE);
        // Invisible, not gone: the status pill keeps its place on both pages.
        settingsButton.setVisibility(state.settingsPage?View.INVISIBLE:View.VISIBLE);
        title.setText(state.settingsPage?R.string.settings:R.string.app_name);
        modeSimple.setSelected(!state.advanced);modeAdvanced.setSelected(state.advanced);
        // The Simple interface sums up the settings on the main page; Advanced shows them below it.
        summaryRows.setVisibility(state.advanced?View.GONE:View.VISIBLE);
        audioRow.setVisibility(state.advanced?View.GONE:View.VISIBLE);
    }

    /** What Connect will use, each row leading to its settings; a missing one in the warning color. */
    private void summary(State state) {
        boolean pocketSet=state.usb||!state.address.isEmpty();
        boolean serverSet=state.serverHost!=null&&state.tokenReady;
        // Connecting needs no brain: the server's brains are learned on the first connection.
        boolean ready=pocketSet&&serverSet;
        summaryTitle.setText(ready?R.string.ready_to_connect:R.string.setup_needed);
        // Simple greets with the companion itself; Advanced keeps the plain section title.
        welcome.setVisibility(state.advanced?View.GONE:View.VISIBLE);
        summaryTitle.setVisibility(state.advanced?View.VISIBLE:View.GONE);
        welcomeOrb.phase(ready?CompanionOrb.Phase.READY:CompanionOrb.Phase.OFF);
        welcomeTitle.setText(ready?R.string.ready_to_connect:R.string.welcome_setup);
        welcomeDetail.setText(ready?R.string.welcome_ready:!pocketSet&&!serverSet?R.string.welcome_both
            :!pocketSet?R.string.welcome_pocket:R.string.welcome_server);
        pocketIcon.setImageResource(state.usb?R.drawable.ic_usb:R.drawable.ic_wifi);
        pocketDetail.setText(state.usb?string(R.string.mode_usb):pocketSet?string(R.string.mode_wifi)+" · "+state.address:string(R.string.pocket_not_set));
        pocketDetail.setTextColor(color(pocketSet?R.color.text_secondary:R.color.warning));
        serverSummary.setText(state.serverHost==null?activity.getString(R.string.server_not_paired)
            :state.tokenReady?state.serverHost:activity.getString(R.string.token_missing));
        serverSummary.setTextColor(color(serverSet?R.color.text_secondary:R.color.warning));
    }

    /** The audio devices, chosen in Settings; the main page names them and warns when one is gone. */
    private void audio(State state) {
        // Null when the chosen device is gone.
        String input=AudioDevices.selectedLabel(activity,true),output=AudioDevices.selectedLabel(activity,false);
        boolean inputGone=input==null,outputGone=output==null;
        inputValue.setText(inputGone?string(R.string.audio_disconnected):input);
        outputValue.setText(outputGone?string(R.string.audio_disconnected):output);
        boolean selecting=!state.talking||(!state.voicePhase.equals("preparing")&&!state.voicePhase.equals("ending"));
        inputRoute.setEnabled(selecting);outputRoute.setEnabled(selecting);audioRow.setEnabled(selecting);
        audioDetail.setText(inputGone&&outputGone?string(R.string.audio_both_gone):inputGone?string(R.string.audio_input_gone)
            :outputGone?string(R.string.audio_output_gone):input+" · "+output);
        audioDetail.setTextColor(color(inputGone||outputGone?R.color.warning:R.color.text_secondary));
    }

    /** What the AI speaks, and the custom instructions with whether the server has accepted them. */
    private void ai(State state) {
        aiLanguageValue.setText(AiPreferences.label(state.aiLanguage,string(R.string.ai_language_auto),AiPreferences.screen(activity)));
        boolean none=state.custom.isEmpty();
        customInstructionsValue.setText(none?string(R.string.custom_instructions_none)
            :string(R.string.custom_instructions_quoted,state.custom.replace('\n',' ')));
        String status=none?null:switch(state.customStatus) {
            case ACCEPTED->null;
            case CHECKING->activity.getString(R.string.custom_instructions_checking);
            case REJECTED->activity.getString(R.string.custom_instructions_rejected,state.customReason);
            case UNCHECKED->state.customReason.isEmpty()?activity.getString(R.string.custom_instructions_unchecked)
                :activity.getString(R.string.custom_instructions_not_checked,state.customReason);
        };
        customInstructionsStatus.setVisibility(status==null?View.GONE:View.VISIBLE);
        customInstructionsStatus.setText(status);
        customInstructionsStatus.setTextColor(color(state.customStatus==AiPreferences.Status.REJECTED?R.color.warning:R.color.text_tertiary));
    }

    private void pill(TextView view,String text,int tint) {
        view.setText(text);view.setTextColor(color(tint==R.color.text_tertiary?R.color.text_secondary:R.color.text_primary));
        view.setCompoundDrawableTintList(ColorStateList.valueOf(color(tint)));
    }

    private void overlay(TextView view,String text,int dot,int background) {
        view.setVisibility(View.VISIBLE);view.setText(text);view.setBackgroundResource(background);
        view.setCompoundDrawableTintList(ColorStateList.valueOf(dot));
    }

    private void picture(State state) {
        // Offline it would be an empty frame; during a session it also carries the Pocket's status, even compact.
        // It belongs to the main page, though it stays in place while that page scrolls.
        viewfinder.setVisibility(state.active&&!state.settingsPage?View.VISIBLE:View.GONE);
        viewfinder.compact(!state.showPreview);
        viewfinder.setClickable(!state.showPreview);
        byte[] image=state.active&&state.showPreview?state.preview:null;
        if(image==null){shown=null;preview.setImageDrawable(null);}
        else if(image!=shown){shown=image;shownAt=SystemClock.elapsedRealtime();preview.setImageBitmap(BitmapFactory.decodeByteArray(image,0,image.length));}
        hiddenScene.setVisibility(state.showPreview?View.GONE:View.VISIBLE);
        hiddenLabel.setVisibility(state.showPreview?View.GONE:View.VISIBLE);
        placeholder.setVisibility(state.showPreview&&image==null?View.VISIBLE:View.GONE);
        placeholder.setText(!state.ready?R.string.waiting_pocket
            :state.usb?R.string.waiting_picture:R.string.tap_refresh);
        viewfinder.guides(image!=null);
        if(image==null)freshness.setVisibility(View.GONE);
        else if(state.usb)overlay(freshness,string(R.string.overlay_live),color(R.color.live),R.drawable.bg_overlay);
        else overlay(freshness,string(R.string.overlay_still,ago((SystemClock.elapsedRealtime()-shownAt)/1000)),0xFFFFFFFF,R.drawable.bg_overlay);
        // The eye shows what a tap does; the header pill already names the transport.
        previewToggle.setImageResource(state.showPreview?R.drawable.ic_eye_off:R.drawable.ic_eye);
        String toggle=activity.getString(state.showPreview?R.string.hide_preview:R.string.show_preview);
        previewToggle.setContentDescription(toggle);previewToggle.setTooltipText(toggle);
    }

    private void camera(State state) {
        JSONObject camera=state.active?state.camera:null;
        boolean known=camera!=null&&state.canRecord&&!camera.isNull("recording");
        boolean recording=known&&camera.optBoolean("recording");
        boolean busy=known&&(camera.optBoolean("transitioning")||camera.optBoolean("storing"));
        long elapsed=camera==null?0:camera.optLong("elapsed_seconds");
        if(!known)rec.setVisibility(View.GONE);
        else if(busy)overlay(rec,string(R.string.overlay_saving),color(R.color.warning),R.drawable.bg_overlay);
        else if(recording)overlay(rec,string(R.string.overlay_rec,clock(elapsed)),0xFFFFFFFF,R.drawable.bg_overlay_record);
        else overlay(rec,string(R.string.overlay_standby),color(R.color.text_secondary),R.drawable.bg_overlay);
        if(camera==null||camera.isNull("battery_percent"))battery.setVisibility(View.GONE);
        else {
            int percent=camera.optInt("battery_percent");battery.setVisibility(View.VISIBLE);battery.setText(NumberFormat.getPercentInstance().format(percent/100.0));
            battery.setTextColor(percent<=15?color(R.color.record):0xFFFFFFFF);
        }
        if(!known||camera.isNull("remaining_seconds"))storage.setVisibility(View.GONE);
        else {storage.setVisibility(View.VISIBLE);storage.setText(duration(camera.optLong("remaining_seconds")));}

        boolean usable=state.controlsReady&&known&&!busy;
        record.setEnabled(usable);record.setAlpha(state.canRecord&&known?(usable?1f:.55f):.3f);
        ViewGroup.LayoutParams size=recordMark.getLayoutParams();size.width=size.height=dp(recording?30:64);
        recordMark.setLayoutParams(size);recordMark.setBackgroundResource(recording?R.drawable.bg_record_square:R.drawable.bg_record_dot);
        record.setContentDescription(string(recording?R.string.stop_recording:R.string.start_recording));
        recordLabel.setText(state.usb?string(R.string.record_usb):!known?string(R.string.record_waiting):busy?string(R.string.record_saving)
            :recording?string(R.string.record_stop,clock(elapsed)):string(R.string.record));
    }

    private void voice(State state) {
        // Null until the server names it.
        String name=state.name==null||state.name.isEmpty()?null:state.name;
        boolean recording=state.canRecord&&state.camera!=null&&state.camera.optBoolean("recording");
        // One button: start a conversation, or end it and keep filming.
        boolean ending="ending".equals(state.voicePhase);
        talk.setText(state.talking?R.string.end_conversation:R.string.start_conversation);
        talk.setBackgroundResource(state.talking?R.drawable.bg_button_tonal:R.drawable.bg_button_primary);
        talk.setTextColor(activity.getColorStateList(state.talking?R.color.pad_icon:R.color.button_primary_text));
        // Ending a conversation never waits on a brain; starting one needs a brain the server offers.
        talk.setEnabled(state.ready&&(state.talking||state.brain!=null)&&!ending);
        sessionBrainRow.show(state);setupBrainRow.show(state);
        boolean canSee=state.brain!=null&&state.brain.vision;
        if(!canSee&&vision.isChecked())vision.setChecked(false);
        vision.setEnabled(canSee);
        vision.setVisibility(state.talking?View.GONE:View.VISIBLE);visionValue.setVisibility(state.talking?View.VISIBLE:View.GONE);
        // During a conversation the session's setting, never the switch: a recreated screen starts with it unchecked.
        boolean sharing=state.talking?state.vision:vision.isChecked();
        boolean canCoach=canSee&&state.brain.proactiveVideo;
        coachingGroup.setVisibility(canCoach?View.VISIBLE:View.GONE);
        pocketCoaching.setEnabled(!state.talking&&canCoach&&sharing);
        if(state.talking)pocketCoaching.setChecked(state.pocketCoaching);
        else if(!canCoach||!sharing)pocketCoaching.setChecked(false);
        visionValue.setText(sharing?R.string.on:R.string.off);visionValue.setTextColor(color(sharing?R.color.accent:R.color.text_secondary));
        if(!state.active){orb.phase(CompanionOrb.Phase.OFF);return;}
        if(!state.ready){
            orb.phase(CompanionOrb.Phase.CONNECTING);voiceTitle.setText(R.string.connecting);
            voiceDetail.setText(R.string.voice_connecting_detail);
        } else if(!state.talking) {
            orb.phase(CompanionOrb.Phase.READY);voiceTitle.setText(R.string.voice_ready);
            voiceDetail.setText(state.maxMinutes>0?string(R.string.voice_ready_limit,minutes(state.maxMinutes)):string(R.string.voice_ready_detail));
        } else switch(state.voicePhase) {
            case "listening"->{orb.phase(CompanionOrb.Phase.LISTENING);
                voiceTitle.setText(name==null?string(R.string.voice_listening_unnamed):string(R.string.voice_listening,name));
                voiceDetail.setText(recording?R.string.voice_recording_detail:R.string.voice_listening_detail);}
            case "talking"->{orb.phase(CompanionOrb.Phase.TALKING);
                voiceTitle.setText(name==null?string(R.string.voice_talking_unnamed):string(R.string.voice_talking,name));
                voiceDetail.setText(recording?R.string.voice_recording_detail:R.string.voice_talking_detail);}
            case "ending"->{orb.phase(CompanionOrb.Phase.CONNECTING);voiceTitle.setText(R.string.voice_ending);
                voiceDetail.setText(R.string.voice_ending_detail);}
            default->{orb.phase(CompanionOrb.Phase.CONNECTING);voiceTitle.setText(R.string.voice_preparing);
                voiceDetail.setText(R.string.voice_preparing_detail);}
        }
    }

    static String clock(long seconds){return seconds>=3600?String.format(Locale.US,"%d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60):String.format(Locale.US,"%02d:%02d",seconds/60,seconds%60);}
    private String duration(long seconds) {
        long minutes=seconds/60;
        return minutes>=60?string(R.string.hours_minutes_short,minutes/60,minutes%60):string(R.string.minutes_short,String.valueOf(minutes));
    }
    private String ago(long seconds) {
        return seconds<5?string(R.string.ago_now):seconds<60?string(R.string.ago_seconds,seconds):string(R.string.ago_minutes,seconds/60);
    }
    /** Whole minutes, or one decimal as the phone writes it (1,5 in German). */
    private String minutes(double value) {
        Locale locale=activity.getResources().getConfiguration().getLocales().get(0);
        return string(R.string.minutes_short,value==Math.rint(value)?String.valueOf((long)value):String.format(locale,"%.1f",value));
    }
}
