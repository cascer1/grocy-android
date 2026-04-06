/*
 * This file is part of Grocy Android.
 *
 * Grocy Android is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Grocy Android is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Grocy Android. If not, see http://www.gnu.org/licenses/.
 *
 * Copyright (c) 2020-2024 by Patrick Zedler and Dominic Zedler
 * Copyright (c) 2024-2025 by Patrick Zedler
 */

package eu.vobar.grocy.viewmodel;

import android.app.Application;
import android.content.SharedPreferences;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.preference.PreferenceManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;
import eu.vobar.grocy.Constants.PREF;
import eu.vobar.grocy.Constants.SETTINGS.CHORES;
import eu.vobar.grocy.Constants.SETTINGS_DEFAULT;
import eu.vobar.grocy.R;
import eu.vobar.grocy.api.GrocyApi;
import eu.vobar.grocy.api.GrocyApi.ENTITY;
import eu.vobar.grocy.fragment.ChoresFragmentArgs;
import eu.vobar.grocy.helper.DownloadHelper;
import eu.vobar.grocy.model.Chore;
import eu.vobar.grocy.model.ChoreEntry;
import eu.vobar.grocy.model.Event;
import eu.vobar.grocy.model.FilterChipLiveData;
import eu.vobar.grocy.model.FilterChipLiveDataAssignment;
import eu.vobar.grocy.model.FilterChipLiveDataStatusChores;
import eu.vobar.grocy.model.FilterChipLiveDataSort;
import eu.vobar.grocy.model.FilterChipLiveDataSort.SortOption;
import eu.vobar.grocy.model.InfoFullscreen;
import eu.vobar.grocy.model.User;
import eu.vobar.grocy.repository.ChoresRepository;
import eu.vobar.grocy.util.ArrayUtil;
import eu.vobar.grocy.util.DateUtil;
import eu.vobar.grocy.util.NumUtil;
import eu.vobar.grocy.util.PrefsUtil;
import eu.vobar.grocy.util.SortUtil;

public class ChoresViewModel extends BaseViewModel {

  private final static String TAG = ChoresViewModel.class.getSimpleName();

  public final static String SORT_NAME = "sort_name";
  public final static String SORT_DUE_DATE = "sort_due_date";
  public final static String SORT_CATEGORY = "sort_category";

  private final SharedPreferences sharedPrefs;
  private final DownloadHelper dlHelper;
  private final GrocyApi grocyApi;
  private final ChoresRepository repository;
  private final DateUtil dateUtil;

  private final MutableLiveData<Boolean> isLoadingLive;
  private final MutableLiveData<InfoFullscreen> infoFullscreenLive;
  private final MutableLiveData<ArrayList<ChoreEntry>> filteredChoreEntriesLive;
  private final MutableLiveData<Integer> currentUserIdLive;
  private final FilterChipLiveDataStatusChores filterChipLiveDataStatus;
  private final FilterChipLiveDataAssignment filterChipLiveDataAssignment;
  private final FilterChipLiveDataSort filterChipLiveDataSort;

  private List<ChoreEntry> choreEntries;
  private HashMap<Integer, Chore> choreHashMap;
  private HashMap<Integer, User> usersHashMap;

  private String searchInput;
  private int choresDueTodayCount;
  private int choresDueSoonCount;
  private int choresOverdueCount;
  private int choresDueCount;
  private final int dueSoonDays;
  private final boolean debug;

  public ChoresViewModel(@NonNull Application application, ChoresFragmentArgs args) {
    super(application);

    sharedPrefs = PreferenceManager.getDefaultSharedPreferences(getApplication());
    debug = PrefsUtil.isDebuggingEnabled(sharedPrefs);

    isLoadingLive = new MutableLiveData<>(false);
    dlHelper = new DownloadHelper(getApplication(), TAG, isLoadingLive::setValue, getOfflineLive());
    grocyApi = new GrocyApi(getApplication());
    repository = new ChoresRepository(application);
    dateUtil = new DateUtil(application);

    infoFullscreenLive = new MutableLiveData<>();
    filteredChoreEntriesLive = new MutableLiveData<>();
    currentUserIdLive = new MutableLiveData<>(sharedPrefs.getInt(PREF.CURRENT_USER_ID, 1));
    dueSoonDays = sharedPrefs.getInt(CHORES.DUE_SOON_DAYS, SETTINGS_DEFAULT.CHORES.DUE_SOON_DAYS);

    filterChipLiveDataStatus = new FilterChipLiveDataStatusChores(
        getApplication(),
        this::updateFilteredChoreEntriesWithTopScroll
    );
    if (NumUtil.isStringInt(args.getStatusFilterId())) {
      if (Integer.parseInt(args.getStatusFilterId())
          == FilterChipLiveDataStatusChores.STATUS_DUE) {
        filterChipLiveDataStatus.setStatus(FilterChipLiveDataStatusChores.STATUS_DUE, null);
      }
    }
    filterChipLiveDataAssignment = new FilterChipLiveDataAssignment(
        getApplication(),
        this::updateFilteredChoreEntriesWithTopScroll
    );
    filterChipLiveDataSort = new FilterChipLiveDataSort(
        getApplication(),
        PREF.CHORES_SORT_MODE,
        PREF.CHORES_SORT_ASCENDING,
        this::updateFilteredChoreEntriesWithTopScroll,
        SORT_DUE_DATE,
        new SortOption(SORT_NAME, getString(R.string.property_name)),
        new SortOption(SORT_DUE_DATE, getString(R.string.property_due_date))
    );
  }

  public void loadFromDatabase(boolean downloadAfterLoading) {
    repository.loadFromDatabase(data -> {
      choreEntries = data.getChoreEntries();
      choreHashMap = ArrayUtil.getChoresHashMap(data.getChores());
      usersHashMap = ArrayUtil.getUsersHashMap(data.getUsers());
      filterChipLiveDataAssignment.setUsers(data.getUsers());

      choresDueTodayCount = 0;
      choresDueSoonCount = 0;
      choresOverdueCount = 0;
      choresDueCount = 0;
      for (ChoreEntry choreEntry : data.getChoreEntries()) {
        if (choreEntry.getNextEstimatedExecutionTime() == null
            || choreEntry.getNextEstimatedExecutionTime().isEmpty()) {
          continue;
        }
        int daysFromNow = DateUtil.getDaysFromNow(choreEntry.getNextEstimatedExecutionTime());
        if (daysFromNow < 0) {
          choresOverdueCount++;
        }
        if (daysFromNow == 0) {
          choresDueTodayCount++;
        }
        if (daysFromNow <= 0) {
          choresDueCount++;
        }
        if (daysFromNow >= 0 && daysFromNow <= dueSoonDays) {
          choresDueSoonCount++;
        }
      }

      filterChipLiveDataStatus
          .setDueTodayCount(choresDueTodayCount)
          .setDueSoonCount(choresDueSoonCount)
          .setOverdueCount(choresOverdueCount)
          .setDueCount(choresDueCount)
          .emitCounts();

      updateFilteredChoreEntries();
      if (downloadAfterLoading) {
        downloadData(false);
      }
    }, error -> onError(error, TAG));
  }

  public void downloadData(boolean forceUpdate) {
    dlHelper.updateData(
        updated -> {
          if (updated) loadFromDatabase(false);
        },
        error -> onError(error, TAG),
        forceUpdate,
        true,
        ChoreEntry.class,
        Chore.class,
        User.class
    );
  }

  public void updateFilteredChoreEntries() {
    ArrayList<ChoreEntry> filteredChoreEntries = new ArrayList<>();

    for (ChoreEntry choreEntry : this.choreEntries) {
      boolean searchContainsItem = true;
      if (searchInput != null && !searchInput.isEmpty()) {
        searchContainsItem = choreEntry.getChoreName().toLowerCase().contains(searchInput);
      }
      if (!searchContainsItem) {
        continue;
      }

      int daysFromNow = DateUtil.getDaysFromNow(choreEntry.getNextEstimatedExecutionTime());
      if (filterChipLiveDataStatus.getStatus() == FilterChipLiveDataStatusChores.STATUS_DUE
          && daysFromNow > 0
          || filterChipLiveDataStatus.getStatus() == FilterChipLiveDataStatusChores.STATUS_OVERDUE
          && daysFromNow >= 0
          || filterChipLiveDataStatus.getStatus() == FilterChipLiveDataStatusChores.STATUS_DUE_TODAY
          && daysFromNow != 0
          || filterChipLiveDataStatus.getStatus() == FilterChipLiveDataStatusChores.STATUS_DUE_SOON
          && !(daysFromNow >= 0 && daysFromNow <= dueSoonDays)) {
        if (choreEntry.getNextEstimatedExecutionTime() != null
            && !choreEntry.getNextEstimatedExecutionTime().isEmpty()) {
          continue;
        }
      }
      if (filterChipLiveDataAssignment.isActive()
          && !NumUtil.isStringInt(choreEntry.getNextExecutionAssignedToUserId())
          || filterChipLiveDataAssignment.isActive()
          && NumUtil.isStringInt(choreEntry.getNextExecutionAssignedToUserId())
          && filterChipLiveDataAssignment.getSelectedId()
          != Integer.parseInt(choreEntry.getNextExecutionAssignedToUserId())) {
        continue;
      }
      filteredChoreEntries.add(choreEntry);
    }

    boolean sortAscending = filterChipLiveDataSort.isSortAscending();
    if (filterChipLiveDataSort.getSortMode().equals(SORT_DUE_DATE)) {
      SortUtil.sortChoreEntriesByNextExecution(filteredChoreEntries, sortAscending);
    } else {
      SortUtil.sortChoreEntriesByName(filteredChoreEntries, sortAscending);
    }

    filteredChoreEntriesLive.setValue(filteredChoreEntries);
  }

  public void updateFilteredChoreEntriesWithTopScroll() {
    updateFilteredChoreEntries();
    sendEvent(Event.SCROLL_UP);
  }

  public void executeChore(ChoreEntry choreEntry, @Nullable String dateTime, boolean skip) {
    String trackedTime;
    if (dateTime == null) {
      trackedTime = choreEntry.getTrackDateOnlyBoolean()
          ? dateUtil.getCurrentDateWithoutTimeStr()
          : dateUtil.getCurrentDateWithTimeStr();
    } else {
      trackedTime = dateTime;
    }
    JSONObject body = new JSONObject();
    try {
      body.put("skipped", skip);
      body.put("tracked_time", trackedTime);
    } catch (JSONException e) {
      if (debug) {
        Log.i(TAG, "executeChore: " + e);
      }
      showErrorMessage();
      return;
    }
    dlHelper.post(
        grocyApi.executeChore(choreEntry.getChoreId()),
        body,
        response -> {
            if (skip) {
                showMessage(getApplication().getString(R.string.msg_chore_executed_skip));
            } else {

                if (trackedTime.equals(dateUtil.getCurrentDateWithoutTimeStr())) {
                    showMessage(getApplication().getString(R.string.msg_chore_executed_now));
                } else {
                    showMessage(getApplication().getString(R.string.msg_chore_executed_past));
                }
            }
          downloadData(false);
          if (debug) {
            Log.i(TAG, "executeChore: " + response);
          }
        },
        error -> {
          showNetworkErrorMessage(error);
          if (debug) {
            Log.i(TAG, "executeChore: " + error);
          }
          downloadData(false);
        }
    );
  }

  public void rescheduleChore(ChoreEntry choreEntry, @Nullable String dateTime) {
    JSONObject jsonObject = new JSONObject();
    try {
      jsonObject.put("rescheduled_date", dateTime != null ? dateTime : JSONObject.NULL);
      jsonObject.put("rescheduled_next_execution_assigned_to_user_id", "");
    } catch (JSONException e) {
      if (debug) {
        Log.e(TAG, "rescheduleChore: " + e);
      }
    }

    dlHelper.put(
        grocyApi.getObject(ENTITY.CHORES, choreEntry.getChoreId()),
        jsonObject,
        response -> {
          downloadData(false);
          if (debug) {
            Log.i(TAG, "rescheduleChore: " + response);
          }
        },
        error -> {
          showNetworkErrorMessage(error);
          if (debug) {
            Log.e(TAG, "rescheduleChore: " + error);
          }
          downloadData(false);
        }
    );
  }

  public boolean isSearchActive() {
    return searchInput != null && !searchInput.isEmpty();
  }

  public void resetSearch() {
    searchInput = null;
    setIsSearchVisible(false);
  }

  public MutableLiveData<ArrayList<ChoreEntry>> getFilteredChoreEntriesLive() {
    return filteredChoreEntriesLive;
  }

  public FilterChipLiveData.Listener getFilterChipLiveDataStatus() {
    return () -> filterChipLiveDataStatus;
  }

  public FilterChipLiveData.Listener getFilterChipLiveDataAssignment() {
    return () -> filterChipLiveDataAssignment;
  }

  public FilterChipLiveData.Listener getFilterChipLiveDataSort() {
    return () -> filterChipLiveDataSort;
  }

  public void updateSearchInput(String input) {
    this.searchInput = input.toLowerCase();
    updateFilteredChoreEntries();
  }

  public String getSortMode() {
    return filterChipLiveDataSort.getSortMode();
  }

  public boolean isSortAscending() {
    return filterChipLiveDataSort.isSortAscending();
  }

  public HashMap<Integer, User> getUsersHashMap() {
    return usersHashMap;
  }

  public HashMap<Integer, Chore> getChoreHashMap() {
    return choreHashMap;
  }

  public boolean hasManualScheduling(int choreId) {
    Chore chore = choreHashMap.get(choreId);
    if (chore == null) return true;
    return chore.getPeriodType().equals(Chore.PERIOD_TYPE_MANUALLY);
  }

  @Override
  public SharedPreferences getSharedPrefs() {
    return sharedPrefs;
  }

  @NonNull
  public MutableLiveData<Boolean> getIsLoadingLive() {
    return isLoadingLive;
  }

  @NonNull
  public MutableLiveData<InfoFullscreen> getInfoFullscreenLive() {
    return infoFullscreenLive;
  }

  public boolean isFeatureEnabled(String pref) {
    if (pref == null) {
      return true;
    }
    return sharedPrefs.getBoolean(pref, true);
  }

  @Override
  protected void onCleared() {
    dlHelper.destroy();
    super.onCleared();
  }

  public static class ChoresViewModelFactory implements ViewModelProvider.Factory {

    private final Application application;
    private final ChoresFragmentArgs args;

    public ChoresViewModelFactory(
        Application application,
        ChoresFragmentArgs args
    ) {
      this.application = application;
      this.args = args;
    }

    @NonNull
    @Override
    @SuppressWarnings("unchecked")
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
      return (T) new ChoresViewModel(application, args);
    }
  }
}
