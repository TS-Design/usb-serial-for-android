package com.hoho.android.usbserial.examples;

import static android.os.Build.VERSION.SDK_INT;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;

import com.hoho.android.usbserial.driver.UsbSerialDriver;
import com.hoho.android.usbserial.driver.UsbSerialPort;
import com.hoho.android.usbserial.driver.UsbSerialProber;
import com.hoho.android.usbserial.util.SerialInputOutputManager;
// import com.hoho.android.usbserial.examples.BuildConfig;

import androidx.lifecycle.ViewModelProvider;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class TerminalFragment extends Fragment implements SerialInputOutputManager.Listener, AdapterView.OnItemSelectedListener {

    public void setMain_mode(RadioGroup main_mode) {
        this.main_mode = main_mode;
    }
    private enum UsbPermission { Unknown, Requested, Granted, Denied }
    private static final String INTENT_ACTION_GRANT_USB = BuildConfig.APPLICATION_ID + ".GRANT_USB";
    private static final int WRITE_WAIT_MILLIS = 2000;
    private static final int READ_WAIT_MILLIS = 2000;
    private static final int UPDATE_INTERVAL_MILLIS = 200;
    private static final int MAX_RECEIVE_LINES = 200;
    private int deviceId, portNum, baudRate;
    private boolean withIoManager;
    private final BroadcastReceiver broadcastReceiver;
    private final Handler mainLooper;
    private final boolean UiMessageSent = false;
    public String priorityCommandValue;
    public String priorityCommand;
    public boolean priorityCommandEnabled;
    //Handler timerHandler;
    //String currentDateTimeString = java.text.DateFormat.getDateTimeInstance().format(new Date());
    private TextView receiveText;
    private ScrollView receiveScrollView;
    private boolean autoScroll = true;
    private TextView SerialNumber;
    private TextView panelVersion;
    public PanelData panelData;
    public boolean duplex = false;
    private TextView timeRemote;
    private RadioGroup main_mode;
    private RadioButton binit;
    private RadioButton bgrav;
    private RadioButton banr;
    private RadioButton bbnr;
    private RadioButton bspy;
    private RadioButton bmicro;
    private RadioButton bdrip;
    private RadioButton bdmd;
    private RadioButton manual;
    private RadioButton cancelManual;
    private Button altButton;
    private Button bulletinButton;
    private Button noChlorineAlarm;
    private Spinner tankDropDown;
    private ArrayAdapter<CharSequence> tankAdapter;
    //private TextView remoteTime;
    private SerialInputOutputManager usbIoManager;
    private UsbSerialPort usbSerialPort;
    private UsbPermission usbPermission = UsbPermission.Unknown;
    public boolean connected = false;
    /* Hoot adds */
    public String tankSizeString = "";
    //public String KEY = "";
    //public String VALUE = "";
    public String remoteMin = "00";
    public String remoteSec = "00";
    public String remoteHr = "00";
    public String remoteYear = "00";
    public String remoteDow = "00";
    public String remoteDay = "00";
    public String remoteMonth = "00";
    public boolean popUpDialogPosted = false;
    //public Menu menu;
    //Button showPopupBtn, closePopupBtn;
    /*  List of data layer commands to process
     *   command index keeps trck of next command to send
     *   command lenght is length of commandList
     */
    public List<String> updateCommandList;
    {
        updateCommandList = new ArrayList<>();
        updateCommandList.add("mode");
        // updateCommandList.add("bok");
        updateCommandList.add("time");
        updateCommandList.add("tank");
        updateCommandList.add("bALT");
        updateCommandList.add("bmantest");
        updateCommandList.add("bair_by");
        updateCommandList.add("xcl");
    }

    public int commandLength = updateCommandList.size();
    public int commandListIndex = 0;
    private boolean clearManualBeforePoll = true;

    public TerminalFragment() {
        broadcastReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if(INTENT_ACTION_GRANT_USB.equals(intent.getAction())) {
                    usbPermission = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                            ? UsbPermission.Granted : UsbPermission.Denied;
                    connect();
                }
            }
        };
        mainLooper = new Handler(Looper.getMainLooper());
        priorityCommandEnabled = false;
        priorityCommandValue = null;
    }
    /*
     * Lifecycle
     */
    final Runnable timeHandler = new Runnable() {
        @Override
        public void run() {
            //String time = panelData.getPanelString("year") + "-" + panelData.getPanelString("month") + "-" + panelData.getPanelString("day") +" " + panelData.getPanelString("hrs") + ":" + panelData.getPanelString("min");
            if(timeRemote != null)
                timeRemote.setText(panelData.getPanelString("time"));
            mainLooper.postDelayed(timeHandler,1000);
        }
    };
    final Runnable waitOnTank = new Runnable() {
        @Override
        public void run() {
            if(panelData.getPanelString("tank").equals("0")) {
                if(!popUpDialogPosted) {
                    showTankPopUp();
                    popUpDialogPosted = true;
                }
                mainLooper.postDelayed(waitOnTank, UPDATE_INTERVAL_MILLIS);
            }
            else {
                // mainLooper.postDelayed(update, UPDATE_INTERVAL_MILLIS);
                popUpDialogPosted = false;
            }
        }
    };
    final Runnable modeSpinner = new Runnable() {
        @Override
        public void run() {

            //Toast.makeText(getActivity(), "modeSpinner  " + dataLayer.getTank(), Toast.LENGTH_SHORT).show();
            // tankDropDown.setSelection(item);
            tankDropDown.setSelection(tankAdapter.getPosition(panelData.getPanelString("tank")));
        }
    };
    final Runnable updateTank = new Runnable() {
        @Override
        public void run() {
            Toast.makeText(getActivity(), "Send Tank " + panelData.getPanelString("tank"), Toast.LENGTH_SHORT).show();
            sendJson("tank", panelData.getPanelString("tank"));
        }
    };
    final Runnable update = new Runnable() { // Send next command to Panel
        public void run() {
            mainLooper.postDelayed(update, UPDATE_INTERVAL_MILLIS);
            if (connected) {
                if (clearManualBeforePoll && panelData.getPanelBool("bmantest")) {
                    sendJson("bmantest", "false");
                    clearManualBeforePoll = false;
                } else if(priorityCommandEnabled == true) {                                // Prempt command loop if priority command
                    sendJson(priorityCommand, priorityCommandValue);
                    priorityCommandEnabled = false;
                    clearManualBeforePoll = true;
                } else {
                    sendJson(updateCommandList.get(commandListIndex++), "Query");
                    clearManualBeforePoll = true;
                }
                if (commandListIndex == commandLength)
                    commandListIndex = 0;
            }
        }
    };
    final Runnable postMsg = new Runnable() {
        public void run() {
            postDataLayer();

            //Toast.makeText(getActivity(), "HID Timeout", Toast.LENGTH_SHORT).show();
        }
    };
    final Runnable setPanelTime = new Runnable() {
        public void run() {
            String currentDate = new SimpleDateFormat("dd MM yyyy", Locale.getDefault()).format(new Date());
            String currentTime = new SimpleDateFormat("HH mm ss", Locale.getDefault()).format(new Date());
            if (connected) {
                String uiTime = currentTime + " " + currentDate;
                priorityCommandEnabled = true;
                priorityCommand = "time";
                priorityCommandValue = uiTime;
                Toast.makeText(getActivity(), "Panel Time Updated", Toast.LENGTH_SHORT).show();
            }
            else
                mainLooper.postDelayed(setPanelTime,1000); // Keep Trying if disconnected
                //Toast.makeText(getActivity(), "HID Timeout", Toast.LENGTH_SHORT).show();
        }
    };

    final Runnable getSerialNumber = new Runnable() {
        public void run() {
            if (panelData.containsKey("snum")) {
                SerialNumber.setText(panelData.getPanelString("snum"));
                sendPriorityCommand("ver", "Query");
                mainLooper.postDelayed(getPanelVersion, 1000);
            } else {
                sendPriorityCommand("snum", "Query");
                mainLooper.postDelayed(getSerialNumber, 1000);
            }
        }
    };

    final Runnable getPanelVersion = new Runnable() {
        public void run() {
            if (panelData.containsKey("ver")) {
                panelVersion.setText(panelData.getPanelString("ver"));
            } else {
                sendPriorityCommand("ver", "Query");
                mainLooper.postDelayed(getPanelVersion, 1000);
            }
        }
    };

    @SuppressWarnings("deprecation")
    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setHasOptionsMenu(true);
        setRetainInstance(true);
        assert getArguments() != null;
        deviceId = getArguments().getInt("device");
        portNum = getArguments().getInt("port");
        baudRate = getArguments().getInt("baud");
        withIoManager = getArguments().getBoolean("withIoManager");
        mainLooper.postDelayed(timeHandler,1000);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            requireActivity().registerReceiver(broadcastReceiver, new IntentFilter(INTENT_ACTION_GRANT_USB), Context.RECEIVER_NOT_EXPORTED);
        } else {
            requireActivity().registerReceiver(broadcastReceiver, new IntentFilter(INTENT_ACTION_GRANT_USB));
        }
        Toast.makeText(getActivity(), "onResume Term", Toast.LENGTH_SHORT).show();
        mainLooper.postDelayed(update, UPDATE_INTERVAL_MILLIS);
        if(usbPermission == UsbPermission.Unknown || usbPermission == UsbPermission.Granted)
            mainLooper.post(this::connect);
    }
    @Override
    public void onPause() {
        mainLooper.removeCallbacks(postMsg);
        mainLooper.removeCallbacks(update);
        if(connected) {
            status("disconnected");
            disconnect();
        }
        getActivity().unregisterReceiver(broadcastReceiver);
        super.onPause();
    }
    // UI
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_terminal, container, false);
        PopUpFragment popUpFragment;
        main_mode = (RadioGroup) view.findViewById(R.id.main_mode);
        bgrav = view.findViewById(R.id.grav);
        binit = view.findViewById(R.id.binit);
        banr = view.findViewById(R.id.banr);
        bbnr = view.findViewById(R.id.bbnr);
        bmicro = view.findViewById(R.id.bmicro);
        bspy = view.findViewById(R.id.bspy);
        bdmd = view.findViewById(R.id.bdmd);
        bdrip = view.findViewById(R.id.bdrip);
        manual = view.findViewById(R.id.manual);
        receiveText = view.findViewById(R.id.receiveText);
        receiveScrollView = view.findViewById(R.id.receiveScrollView);
        receiveScrollView.setOnTouchListener((v, event) -> {
            ScrollView sv = (ScrollView) v;
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                autoScroll = false;
            } else if (event.getAction() == MotionEvent.ACTION_UP
                    || event.getAction() == MotionEvent.ACTION_CANCEL) {
                sv.post(() -> {
                    int maxScroll = sv.getChildAt(0).getHeight() - sv.getHeight();
                    if (sv.getScrollY() >= maxScroll - 8) autoScroll = true;
                });
            }
            return false;
        });
        SerialNumber = view.findViewById(R.id.SerialNumber);
        panelVersion = view.findViewById(R.id.panelVersion);
        timeRemote = view.findViewById(R.id.timeRemote);
        altButton = view.findViewById(R.id.altButton);
        bulletinButton = view.findViewById(R.id.bulletButton);
        noChlorineAlarm = view.findViewById(R.id.noChlorineAlarm);
        bgrav.setOnClickListener(v -> gravCallback());  // something is always true
        banr.setOnClickListener(v -> anrCallback());
        bbnr.setOnClickListener(v -> bbnrCallback());
        bspy.setOnClickListener(v -> bspyCallback());
        bmicro.setOnClickListener(v -> bmicroCallback());
        bdmd.setOnClickListener(v -> bdmdCallback());
        bdrip.setOnClickListener(v -> bdripCallback());
        binit.setOnClickListener(v -> binitCallback());
        manual.setOnClickListener(v -> manualCallback());
        altButton.setOnClickListener(v -> altButtonCallback());
        bulletinButton.setOnClickListener(v -> bulletCallBack());
        noChlorineAlarm.setOnClickListener(v -> noChlorineAlarmCallback());
        //cancelManual.setOnClickListener(v -> cancelManualCallback());

        /* Spinner Tank Size */
        tankDropDown = view.findViewById(R.id.tankDropDown);
        tankAdapter = ArrayAdapter.createFromResource(requireActivity(), R.array.tankArray, R.layout.mode_spinner);
        tankAdapter.setDropDownViewResource(R.layout.mode_spinner);
        tankDropDown.setAdapter(tankAdapter);
        tankDropDown.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                long tankIndex = parent.getItemIdAtPosition(position);
                if(tankIndex == 3)
                    tankSizeString = "1000";
                else if(tankIndex == 2)
                    tankSizeString = "750";
                else if(tankIndex == 1)
                    tankSizeString = "500";
                else
                    tankSizeString = "0";
                panelData.setPanel("tank", tankSizeString);
                if(tankIndex != 0)                                              // prevent from reseting Panel tank size on default
                    mainLooper.post(updateTank);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                Toast.makeText(getActivity(), "Spinner Nothing", Toast.LENGTH_SHORT).show();
            }
        });
        /* Start Panel Data */
        panelData = new ViewModelProvider(requireActivity()).get(PanelViewModel.class).panelData;
        /* Get Panel Serial Number and write to SerialNumber EditText */
        // sendPriorityCommand("snum","Query");
        mainLooper.postDelayed(getSerialNumber,1000);
        return view;
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        updateModeSelection();
    }

    public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
        // An item was selected. You can retrieve the selected item using
        // parent.getItemAtPosition(pos)
    }

    public void onNothingSelected(AdapterView<?> parent) {
        // Another interface callback
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onCreateOptionsMenu(@NonNull Menu menu, MenuInflater inflater) {
        inflater.inflate(R.menu.menu_terminal, menu);
    }

    @SuppressWarnings("deprecation")
    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.clear) {
            receiveText.setText("");
            return true;
        } else if (id == R.id.send_break) {
            if (!connected) {
                Toast.makeText(getActivity(), "not connected", Toast.LENGTH_SHORT).show();
            } else {
                try {
                    usbSerialPort.setBreak(true);
                    Thread.sleep(100); // should show progress bar instead of blocking UI thread
                    usbSerialPort.setBreak(false);
                    SpannableStringBuilder spn = new SpannableStringBuilder();
                    spn.append("send <break>\n");
                    spn.setSpan(new ForegroundColorSpan(ContextCompat.getColor(requireContext(), R.color.colorSendText)), 0, spn.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                    appendReceiveText(spn);
                } catch (UnsupportedOperationException ignored) {
                    Toast.makeText(getActivity(), "BREAK not supported", Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    Toast.makeText(getActivity(), "BREAK failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }
            return true;
        } else if (id == R.id.update_time) {
            mainLooper.post(setPanelTime);
            return true;
        } else {
            return super.onOptionsItemSelected(item);
        }
    }

    /*
     * Serial
     */
    @Override
    public void onNewData(byte[] data) {
        mainLooper.post(() -> {
            receive(data); });
    }

    @Override
    public void onRunError(Exception e) {
        mainLooper.post(() -> {
            status("connection lost: " + e.getMessage());
            disconnect();
        });
    }

    /*
     * Serial + UI
     */
    public void sendPriorityCommand(String pCmd, String pValue) {
        priorityCommandEnabled = true;
        priorityCommand = pCmd;
        priorityCommandValue = pValue;
    }

    private void connect() {
        UsbDevice device = null;
        UsbManager usbManager = (UsbManager) getActivity().getSystemService(Context.USB_SERVICE);
        for(UsbDevice v : usbManager.getDeviceList().values())
            if(v.getDeviceId() == deviceId)
                device = v;
        if(device == null) {
            status("connection failed: device not found");
            return;
        }
        UsbSerialDriver driver = UsbSerialProber.getDefaultProber().probeDevice(device);
        if(driver == null) {
            driver = CustomProber.getCustomProber().probeDevice(device);
        }
        if(driver == null) {
            status("connection failed: no driver for device");
            return;
        }
        if(driver.getPorts().size() < portNum) {
            status("connection failed: not enough ports at device");
            return;
        }
        usbSerialPort = driver.getPorts().get(portNum);
        UsbDeviceConnection usbConnection = usbManager.openDevice(driver.getDevice());
        if(usbConnection == null && usbPermission == UsbPermission.Unknown && !usbManager.hasPermission(driver.getDevice())) {
            usbPermission = UsbPermission.Requested;
            int flags = SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0;
            PendingIntent usbPermissionIntent = PendingIntent.getBroadcast(getActivity(), 0, new Intent(INTENT_ACTION_GRANT_USB), flags);
            usbManager.requestPermission(driver.getDevice(), usbPermissionIntent);
            return;
        }
        if(usbConnection == null) {
            if (!usbManager.hasPermission(driver.getDevice()))
                status("connection failed: permission denied");
            else
                status("connection failed: open failed");
            return;
        }

        try {
            usbSerialPort.open(usbConnection);
            usbSerialPort.setParameters(baudRate, 8, 1, UsbSerialPort.PARITY_NONE);
            usbSerialPort.setDTR(true);
            usbSerialPort.setRTS(true);        usbIoManager = new SerialInputOutputManager(usbSerialPort, this);
            usbIoManager.setReadTimeout(200); // ms
            usbIoManager.start();
            status("connected");
            commandListIndex = 0;
            clearManualBeforePoll = true;
            connected = true;
        } catch (Exception e) {
            status("connection failed: " + e.getMessage());
            disconnect();
        }
    }
    private void disconnect() {
        connected = false;
        if(usbIoManager != null) {
            usbIoManager.setListener(null);
            usbIoManager.stop();
        }
        usbIoManager = null;
        try {
            usbSerialPort.close();
        } catch (IOException ignored) {}
        usbSerialPort = null;
    }
    public void postDataLayer() {
        if (!isAdded() || getContext() == null) return;
        boolean enableMode = false;
        String tankItemIndex = "";
        // Restore terminal raw data display: show each received key:value pair
        if (panelData.containsKey("KEY") && panelData.containsKey("VALUE")) {
            SpannableStringBuilder spn = new SpannableStringBuilder(
                    panelData.getPanelString("KEY") + ":" + panelData.getPanelString("VALUE") + "\n");
            appendReceiveText(spn);
        }
        updateModeSelection();
        if (panelData.containsKey("tank")) {
            tankItemIndex = "0";
            if (panelData.getPanelString("tank").equals( "500"))
                tankItemIndex = "500/600";
            if (panelData.getPanelString("tank").equals( "750"))
                tankItemIndex = "750/900";
            if (panelData.getPanelString("tank").equals("1000"))
                tankItemIndex = "1000/1200";

            tankDropDown.setSelection(tankAdapter.getPosition(tankItemIndex));
            enableMode = !panelData.getPanelString("tank").equals("0");
        }
        if (panelData.containsKey("bALT")) {
            if (panelData.getPanelBool("bALT"))
                altButton.setText("Duplex");
            else
                altButton.setText(("Simplex"));
        }
        if (panelData.containsKey("bair_by")) {
            if (panelData.getPanelBool("bair_by")) {
                bulletinButton.setTextColor(Color.BLACK);
                bulletinButton.setBackgroundColor(ContextCompat.getColor(getContext(), R.color.red));
                bulletinButton.setText(("Bullet On"));
            } else {
                bulletinButton.setTextColor(Color.BLACK);
                bulletinButton.setBackgroundColor(ContextCompat.getColor(getContext(), R.color.textOff));
                bulletinButton.setText("Bullet Off");
            }
        }
        if (panelData.containsKey("xcl")) {
            if (panelData.getPanelBool("xcl")) {
                noChlorineAlarm.setTextColor(Color.BLACK);
                noChlorineAlarm.setBackgroundColor(ContextCompat.getColor(getContext(), R.color.red));
                noChlorineAlarm.setText("Cl Alarm On");
            } else {
                noChlorineAlarm.setTextColor(Color.BLACK);
                noChlorineAlarm.setBackgroundColor(ContextCompat.getColor(getContext(), R.color.textOff));
                noChlorineAlarm.setText("Cl Alarm Off");
            }
        }
        if (main_mode != null) {
            for(int i = 0; i < main_mode.getChildCount(); i++){
                main_mode.getChildAt(i).setEnabled(enableMode);
            }
        }
         if(!popUpDialogPosted) {
            if(panelData.containsKey("tank") && panelData.getPanelString("tank").equals("0")) {
                //showTankPopUp();
                popUpDialogPosted = true;
            }
        }
    }

    private void updateModeSelection() {
        if (panelData == null) return;
        if (main_mode == null) {
            View view = getView();
            if (view != null) {
                main_mode = view.findViewById(R.id.main_mode);
            }
        }
        if (main_mode == null) return;
        int buttonId = modeButtonId(panelData.getPanelString("mode"));
        if (buttonId != View.NO_ID) {
            main_mode.check(buttonId);
        }
    }

    static int modeButtonId(String mode) {
        if (mode == null) return View.NO_ID;
        switch (mode) {
            case "bANR": return R.id.banr;
            case "bNR":
            case "bBNR": return R.id.bbnr;
            case "bDMD": return R.id.bdmd;
            case "bSPY": return R.id.bspy;
            case "bDRIP": return R.id.bdrip;
            case "bMICRO": return R.id.bmicro;
            case "bGRAV": return R.id.grav;
            case "bmantest": return R.id.manual;
            case "binit": return R.id.binit;
            default: return View.NO_ID;
        }
    }
    public void modeEnable(RadioGroup main_mode) {
    }       // TODO modeEnable() No code
    public void altButtonCallback() {
        if(panelData.containsKey("bALT")){
            if(panelData.getPanelBool("bALT")) {
                altButton.setText("Simplex");
                sendPriorityCommand("bALT", "false");
            } else {
                altButton.setText("Duplex");
                sendPriorityCommand("bALT", "true");
            }
        }
    }
    public void bulletCallBack() {
        if(panelData.containsKey("bair_by")){
            if(panelData.getPanelBool("bair_by")) {
                sendPriorityCommand("bair_by", "false");
            } else {
                altButton.setText("Bullet On");
                sendPriorityCommand("bair_by", "true");
            }
        }
    }
    public void noChlorineAlarmCallback() {
        if(panelData.containsKey("xcl")){
            if(panelData.getPanelBool("xcl")) {
                sendPriorityCommand("xcl", "false");
            } else {
                sendPriorityCommand("xcl", "true");
            }
        }
    }
    public void getPanelStatus() {  // depriciate TOOD delete me
 /*       if(check5lTime()) {
            Toast.makeText(getActivity(), "Update 5L Time", Toast.LENGTH_SHORT).show();
        }*/

        mainLooper.postDelayed(update, UPDATE_INTERVAL_MILLIS);
        //mainLooper.postDelayed(clearAck, 200);
        if (connected) {
            if (panelData.getPanelString("bmantest").equals("true"))                     // inset manual in this timeslot
                sendJson("bmantest", "false");                // resume current panel mode
            else {
                sendJson(updateCommandList.get(commandListIndex++), "Query");
                if (commandListIndex == commandLength)
                    commandListIndex = 0;
            }
        }
    }
    public void showTankPopUp() {
        DialogFragment newFragment = new PopUpFragment();
        assert getParentFragmentManager() != null;
        newFragment.show(getParentFragmentManager(), "tank");
    }
    private void setTextViewFlavor(TextView textview, String value) {
        if (value.equalsIgnoreCase("true")) {
            textview.setBackgroundColor(ContextCompat.getColor(getContext(), R.color.textGoodBackground));
            textview.setTextColor(Color.BLACK);
        }
        else {
            textview.setBackgroundColor(Color.BLACK);
            textview.setTextColor(Color.WHITE);
        }
    }
    private boolean check5lTime() {
        Calendar rightNow = Calendar.getInstance();
        int hour = rightNow.get(Calendar.HOUR_OF_DAY);

        sendJson("hour", String.valueOf(hour));

        int minute = rightNow.get(Calendar.MINUTE);
        sendJson("min", String.valueOf(minute));
        int second = rightNow.get(Calendar.SECOND);
        sendJson("sec", String.valueOf(second));
        int month = rightNow.get(Calendar.DAY_OF_MONTH);
        sendJson("month", String.valueOf(month));
        int day = rightNow.get(Calendar.DAY_OF_MONTH);
        sendJson("day", String.valueOf(day));
        int year = rightNow.get(Calendar.YEAR);
        sendJson("year", String.valueOf(year));
        return true;
    }
    private SpannableStringBuilder localTime(int remoteHr, int remoteMin, int remoteSec){
        SpannableStringBuilder remoteTime = new SpannableStringBuilder();
        remoteTime.append(String.valueOf(remoteHr));
        remoteTime.append(":");
        remoteTime.append(String.valueOf(remoteMin));
        remoteTime.append(":");
        remoteTime.append(String.valueOf(remoteSec));
        return(remoteTime);
    }
    private SpannableStringBuilder updateTime(String remoteYear, String remoteMonth, String remoteDay, String remoteHr, String remoteMin, String remoteSec){
        SpannableStringBuilder updateTime = new SpannableStringBuilder();
        updateTime.append(remoteDay);
        updateTime.append("-");
        updateTime.append(remoteDay);
        updateTime.append("-");
        updateTime.append(remoteYear);
        updateTime.append("-");
        updateTime.append(remoteDay);
        updateTime.append("-");
        updateTime.append(remoteHr);
        updateTime.append(":");
        updateTime.append(remoteMin);
        updateTime.append(":");
        updateTime.append(remoteSec);
        return(updateTime);
    }
    private void ackModeCmd(RadioButton activeButton){
        bgrav.setTextColor(Color.WHITE);
        banr.setTextColor(Color.WHITE);
        bbnr.setTextColor(Color.WHITE);
        bspy.setTextColor(Color.WHITE);
        bdrip.setTextColor(Color.WHITE);
        bdmd.setTextColor(Color.WHITE);
        if(activeButton == bgrav)
            bgrav.setTextColor(Color.GREEN);
        else if (activeButton == banr)
            banr.setTextColor(Color.GREEN);
        else if (activeButton == bbnr)
            bbnr.setTextColor(Color.GREEN);
        else if (activeButton == bspy)
            bspy.setTextColor(Color.GREEN);
        else if (activeButton == bdrip)
            bdrip.setTextColor(Color.GREEN);
        else if (activeButton == bdmd)
            bdmd.setTextColor(Color.GREEN);
    }
    private void cancelManualCallback(){ // TODO need this?
        View TerminalLayout = getActivity().findViewById(R.id.TerminalLayout);
        ViewGroup parent = (ViewGroup) TerminalLayout.getParent();
        int index = parent.indexOfChild(TerminalLayout);
        parent.removeView(TerminalLayout);
        TerminalLayout = getLayoutInflater().inflate(R.layout.fragment_terminal, parent, false);
        parent.addView(TerminalLayout, index);

    }
    private void gravCallback() {
        sendJson("bGRAV","true");
        Bundle args = new Bundle();
        args.putInt("device", deviceId);
        args.putInt("port", portNum);
        args.putInt("baud", baudRate);
        args.putBoolean("withIoManager", withIoManager);
        Fragment TerminalFragment = new GravFrag();
        TerminalFragment.setArguments(args);
        getParentFragmentManager().beginTransaction().replace(R.id.fragment, TerminalFragment, "gravity").addToBackStack(null).commit();
    }
    private void anrCallback() {
        sendJson("bANR","true");
//        sendPriorityCommand("bANR","true");
        Bundle args = new Bundle();
        args.putInt("device", deviceId);
        args.putInt("port", portNum);
        args.putInt("baud", baudRate);
        args.putBoolean("withIoManager", withIoManager);
        Fragment TerminalFragment = new AnrFragment();
        TerminalFragment.setArguments(args);
        getParentFragmentManager().beginTransaction().replace(R.id.fragment, TerminalFragment, "anr").addToBackStack(null).commit();
    }
    private void manualCallback() {
        /*View TerminalLayout = getActivity().findViewById(R.id.TerminalLayout);
        ViewGroup parent = (ViewGroup) TerminalLayout.getParent();
        int index = parent.indexOfChild(TerminalLayout);
        parent.removeView(TerminalLayout);
        TerminalLayout = getLayoutInflater().inflate(R.layout.manual_main, parent, false);
        parent.addView(TerminalLayout, index);*/
        //sendJson("bANR","true");
        sendJson("bmantest","true");                // suspend current panel mode
        disconnect();
        Bundle args = new Bundle();
        args.putInt("device", deviceId);
        args.putInt("port", portNum);
        args.putInt("baud", baudRate);
        args.putBoolean("withIoManager", withIoManager);
        Fragment TerminalFragment = new manualClass();
        TerminalFragment.setArguments(args);
        getParentFragmentManager().beginTransaction().replace(R.id.fragment, TerminalFragment, "manual").addToBackStack(null).commit();
    }
    private void bbnrCallback() {
        sendJson("bBNR","true");
        Bundle args = new Bundle();
        args.putInt("device", deviceId);
        args.putInt("port", portNum);
        args.putInt("baud", baudRate);
        args.putBoolean("withIoManager", withIoManager);
        args.putBoolean("isBNR", true);
        Fragment fragment = new AnrFragment();
        fragment.setArguments(args);
        getParentFragmentManager().beginTransaction().replace(R.id.fragment, fragment, "bnr").addToBackStack(null).commit();
    }
    private void bspyCallback() {
        sendJson("bSPY","true");
        Bundle args = new Bundle();
        args.putInt("device", deviceId);
        args.putInt("port", portNum);
        args.putInt("baud", baudRate);
        args.putBoolean("withIoManager", withIoManager);
        Fragment TerminalFragment = new NightSpray();
        TerminalFragment.setArguments(args);
        getParentFragmentManager().beginTransaction().replace(R.id.fragment, TerminalFragment, "nightspray").addToBackStack(null).commit();
    }
    private void bmicroCallback() {
        sendJson("bMICRO","true");
        Bundle args = new Bundle();
        args.putInt("device", deviceId);
        args.putInt("port", portNum);
        args.putInt("baud", baudRate);
        args.putInt("microdose", 1);
        args.putBoolean("withIoManager", withIoManager);
        Fragment TerminalFragment = new Drip();
        TerminalFragment.setArguments(args);
        getParentFragmentManager().beginTransaction().replace(R.id.fragment, TerminalFragment, "drip").addToBackStack(null).commit();
    }
    private void bdmdCallback() {
        sendJson("bDMD", "true");
        Bundle args = new Bundle();
        args.putInt("device", deviceId);
        args.putInt("port", portNum);
        args.putInt("baud", baudRate);
        args.putBoolean("withIoManager", withIoManager);
        Fragment TerminalFragment = new Demand();
        TerminalFragment.setArguments(args);
        getParentFragmentManager().beginTransaction().replace(R.id.fragment, TerminalFragment, "demand").addToBackStack(null).commit();
    }
    private void bdripCallback() {
        sendJson("bDRIP", "true");
        Bundle args = new Bundle();
        args.putInt("device", deviceId);
        args.putInt("port", portNum);
        args.putInt("baud", baudRate);
        args.putInt("microdose", 0);
        args.putBoolean("withIoManager", withIoManager);
        Fragment TerminalFragment = new Drip();
        TerminalFragment.setArguments(args);
        getParentFragmentManager().beginTransaction().replace(R.id.fragment, TerminalFragment, "drip").addToBackStack(null).commit();
    }
    private void binitCallback() {
//        if(dataLayer.getTank().equals("0") && main_mode.isEnabled())
//            main_mode.setEnabled(false);
//        else
//            main_mode.setEnabled(true);
    }
    private boolean sendJson(String cmd, String value) {
        return SerialCommandSupport.sendJson(
                cmd,
                value,
                connected,
                getActivity(),
                usbSerialPort,
                WRITE_WAIT_MILLIS,
                this::onRunError,
                this::appendSendText
        );
    }

    private void send(String str) {
        SerialCommandSupport.send(
                str,
                connected,
                getActivity(),
                usbSerialPort,
                WRITE_WAIT_MILLIS,
                this::onRunError,
                this::appendSendText
        );
    }

    private void appendSendText(String str) {
        SpannableStringBuilder spn = new SpannableStringBuilder();
        spn.append(str);
        spn.setSpan(new ForegroundColorSpan(ContextCompat.getColor(requireContext(), R.color.colorSendText)), 0, spn.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        appendReceiveText(spn);
    }
    private void read() {
        if(!connected) {
            Toast.makeText(getActivity(), "not connected", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            byte[] buffer = new byte[8192];
            int len = usbSerialPort.read(buffer, READ_WAIT_MILLIS);
/*            if(len == -1)
                msgAck = false;
            else
                msgAck = true;*/
            receive(Arrays.copyOf(buffer, len));
        } catch (IOException e) {
            // when using read with timeout, USB bulkTransfer returns -1 on timeout _and_ errors
            // like connection loss, so there is typically no exception thrown here on error
            status("connection lost: " + e.getMessage());
            disconnect();
        }
    }
    public void receive(byte[] data) {
        if(data.length > 0) {
            panelData.parse(data, () -> mainLooper.post(postMsg));
        }
    }
    void status(String str) {
        SpannableStringBuilder spn = new SpannableStringBuilder(str+'\n');
        spn.setSpan(new ForegroundColorSpan(ContextCompat.getColor(requireContext(), R.color.yellow)), 0, spn.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        appendReceiveText(spn);
    }

    private void appendReceiveText(SpannableStringBuilder spn) {
        receiveText.append(spn);
        trimReceiveText();
        if (autoScroll) {
            receiveScrollView.post(() -> receiveScrollView.fullScroll(View.FOCUS_DOWN));
        }
    }

    private void trimReceiveText() {
        android.text.Editable text = receiveText.getEditableText();
        int lineCount = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') lineCount++;
        }
        if (lineCount > MAX_RECEIVE_LINES) {
            int linesToRemove = lineCount - MAX_RECEIVE_LINES;
            int pos = 0;
            int removed = 0;
            while (removed < linesToRemove && pos < text.length()) {
                if (text.charAt(pos) == '\n') removed++;
                pos++;
            }
            text.delete(0, pos);
        }
    }
}
