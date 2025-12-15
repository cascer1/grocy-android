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
import androidx.annotation.NonNull;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.preference.PreferenceManager;
import java.util.List;
import eu.vobar.grocy.Constants;
import eu.vobar.grocy.Constants.SETTINGS.BEHAVIOR;
import eu.vobar.grocy.Constants.SETTINGS_DEFAULT;
import eu.vobar.grocy.form.FormDataMasterProductCatLocation;
import eu.vobar.grocy.fragment.MasterProductCatLocationFragmentArgs;
import eu.vobar.grocy.helper.DownloadHelper;
import eu.vobar.grocy.model.InfoFullscreen;
import eu.vobar.grocy.model.Location;
import eu.vobar.grocy.model.Product;
import eu.vobar.grocy.model.Store;
import eu.vobar.grocy.repository.MasterProductRepository;
import eu.vobar.grocy.util.PrefsUtil;
import eu.vobar.grocy.util.VersionUtil;

public class MasterProductCatLocationViewModel extends BaseViewModel {

  private static final String TAG = MasterProductCatLocationViewModel.class.getSimpleName();

  private final SharedPreferences sharedPrefs;
  private final DownloadHelper dlHelper;
  private final MasterProductRepository repository;
  private final FormDataMasterProductCatLocation formData;
  private final MasterProductCatLocationFragmentArgs args;

  private final MutableLiveData<Boolean> isLoadingLive;
  private final MutableLiveData<InfoFullscreen> infoFullscreenLive;

  private List<Location> locations;
  private List<Store> stores;

  private Runnable queueEmptyAction;
  private final boolean debug;
  private final boolean isActionEdit;

  public MasterProductCatLocationViewModel(
      @NonNull Application application,
      @NonNull MasterProductCatLocationFragmentArgs startupArgs
  ) {
    super(application);

    sharedPrefs = PreferenceManager.getDefaultSharedPreferences(getApplication());
    debug = PrefsUtil.isDebuggingEnabled(sharedPrefs);

    isLoadingLive = new MutableLiveData<>(false);
    dlHelper = new DownloadHelper(getApplication(), TAG, isLoadingLive::setValue, getOfflineLive());
    repository = new MasterProductRepository(application);
    formData = new FormDataMasterProductCatLocation(
        application,
        sharedPrefs.getBoolean(BEHAVIOR.BEGINNER_MODE, SETTINGS_DEFAULT.BEHAVIOR.BEGINNER_MODE)
    );
    args = startupArgs;
    isActionEdit = startupArgs.getAction().equals(Constants.ACTION.EDIT);
    infoFullscreenLive = new MutableLiveData<>();
  }

  public FormDataMasterProductCatLocation getFormData() {
    return formData;
  }

  public boolean isActionEdit() {
    return isActionEdit;
  }

  public Product getFilledProduct() {
    return args.getProduct() != null ? formData.fillProduct(args.getProduct()) : null;
  }

  public void loadFromDatabase(boolean downloadAfterLoading) {
    repository.loadFromDatabase(data -> {
      this.locations = data.getLocations();
      this.stores = data.getStores();
      formData.getLocationsLive().setValue(this.locations);
      formData.getStoresLive().setValue(this.stores);
      if (downloadAfterLoading) {
        downloadData(false);
      } else {
        if (queueEmptyAction != null) {
          queueEmptyAction.run();
          queueEmptyAction = null;
        }
        formData.fillWithProductIfNecessary(args.getProduct());
      }
    }, error -> onError(error, TAG));
  }

  public void downloadData(boolean forceUpdate) {
    dlHelper.updateData(
        updated -> {
          if (updated) {
            loadFromDatabase(false);
          } else {
            if (queueEmptyAction != null) {
              queueEmptyAction.run();
              queueEmptyAction = null;
            }
            formData.fillWithProductIfNecessary(args.getProduct());
          }
        }, error -> onError(error, null),
        forceUpdate,
        false,
        Location.class,
        Store.class
    );
  }

  @NonNull
  public MutableLiveData<Boolean> getIsLoadingLive() {
    return isLoadingLive;
  }

  @NonNull
  public MutableLiveData<InfoFullscreen> getInfoFullscreenLive() {
    return infoFullscreenLive;
  }

  public void setQueueEmptyAction(Runnable queueEmptyAction) {
    this.queueEmptyAction = queueEmptyAction;
  }

  public boolean showConsumeLocationOption() {
    return VersionUtil.isGrocyServerMin330(sharedPrefs);
  }

  @Override
  protected void onCleared() {
    dlHelper.destroy();
    super.onCleared();
  }

  public static class MasterProductCatLocationViewModelFactory implements
      ViewModelProvider.Factory {

    private final Application application;
    private final MasterProductCatLocationFragmentArgs args;

    public MasterProductCatLocationViewModelFactory(
        Application application,
        MasterProductCatLocationFragmentArgs args
    ) {
      this.application = application;
      this.args = args;
    }

    @NonNull
    @Override
    @SuppressWarnings("unchecked")
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
      return (T) new MasterProductCatLocationViewModel(application, args);
    }
  }
}
